/*
** pz-luajit native C bridge (Priorities 1 & 3, foundation for Priorities 2, 4-7).
**
** Owns per-state flat ref table, weak handle->userdata / handle->C-closure caches,
** direct C-closure upcall trampoline with inline argument/return staging, and
** critical-safe read-only table lookup helpers.
*/
#define lj_pzbridge_c
#define LUA_CORE

#include <stdlib.h>
#include <string.h>

#include "lj_obj.h"
#include "lj_bc.h"
#include "lj_gc.h"
#include "lj_err.h"
#include "lj_str.h"
#include "lj_tab.h"
#include "lj_func.h"
#include "lj_udata.h"
#include "lj_meta.h"
#include "lj_state.h"
#include "lj_frame.h"
#include "lj_pzbridge.h"

#define PZ_MAX_METATABLE_HOPS 100

typedef struct PzState {
  PzDispatchFn dispatch_fn;
  int32_t      state_id;

  /* Strong reference slots indexed by 1-based ref id (marked by pz_gc_mark). */
  TValue  *refs;
  int32_t *ref_free;
  int32_t  refs_cap;
  int32_t  refs_used;      /* high-water mark, 1-based (0 unused) */
  int32_t  ref_free_top;

  /* Weak cache: Java handleId -> GCudata* (cleared in atomic() & lj_udata_free). */
  GCudata **udata_by_id;
  int32_t   udata_cap;
  int32_t   udata_max_id;

  /* Weak cache: JavaFunction handleId -> GCfunc* (cleared in atomic() & lj_func_free). */
  GCfunc  **cfunc_by_id;
  int32_t   cfunc_cap;
  int32_t   cfunc_max_id;

  /* Pinned bridge callbacks (marked by pz_gc_mark). */
  TValue   errcap;
  TValue   gcfn;

  /* Internal bridge C closures skipped by pz_snapshot_frames / pz_frame_count. */
  GCfunc  *internal_cfns[16];
  int32_t  internal_cfn_count;

  /* Monotonic counter bumped in pz_gc_clearweak before string sweep (invalidates Java GCstr* cache). */
  int32_t     gc_gen;

  /* Pre-allocated re-entrant call-frame staging stack for Lua -> Java upcalls. */
  int32_t     depth;
  PzCallFrame frames[PZ_MAX_CALL_DEPTH];
} PzState;

/* ---- Internal helpers -------------------------------------------------- */

static LJ_AINLINE PzState *pz_of(lua_State *L)
{
  return (PzState *)G(L)->pz_state;
}

static LJ_AINLINE TValue *pz_idx2adr(lua_State *L, int32_t idx)
{
  if (idx > 0) {
    TValue *o = L->base + (idx - 1);
    return o < L->top ? o : niltv(L);
  } else if (idx > LUA_REGISTRYINDEX) {
    TValue *o = L->top + idx;
    return o >= L->base ? o : niltv(L);
  }
  return niltv(L);
}

static int32_t pz_ref_alloc(PzState *ps, cTValue *tv)
{
  int32_t ref;
  if (ps->ref_free_top > 0) {
    ref = ps->ref_free[--ps->ref_free_top];
  } else {
    ref = ++ps->refs_used;
    if (LJ_UNLIKELY(ref >= ps->refs_cap)) {
      int32_t new_cap = ps->refs_cap ? ps->refs_cap * 2 : 256;
      while (new_cap <= ref) new_cap *= 2;
      TValue *nr = (TValue *)realloc(ps->refs, (size_t)new_cap * sizeof(TValue));
      int32_t *nf = (int32_t *)realloc(ps->ref_free, (size_t)new_cap * sizeof(int32_t));
      if (!nr || !nf) {
        if (nr) ps->refs = nr;
        if (nf) ps->ref_free = nf;
        return 0;
      }
      for (int32_t i = ps->refs_cap; i < new_cap; i++) setnilV(&nr[i]);
      ps->refs = nr;
      ps->ref_free = nf;
      ps->refs_cap = new_cap;
    }
  }
  ps->refs[ref] = *tv;
  return ref;
}

static void pz_ensure_udata_cap(PzState *ps, int32_t id)
{
  if (LJ_LIKELY(id < ps->udata_cap)) return;
  int32_t new_cap = ps->udata_cap ? ps->udata_cap * 2 : 256;
  while (new_cap <= id) new_cap *= 2;
  GCudata **nu = (GCudata **)realloc(ps->udata_by_id, (size_t)new_cap * sizeof(GCudata *));
  if (!nu) return;
  memset(nu + ps->udata_cap, 0, (size_t)(new_cap - ps->udata_cap) * sizeof(GCudata *));
  ps->udata_by_id = nu;
  ps->udata_cap = new_cap;
}

static void pz_ensure_cfunc_cap(PzState *ps, int32_t id)
{
  if (LJ_LIKELY(id < ps->cfunc_cap)) return;
  int32_t new_cap = ps->cfunc_cap ? ps->cfunc_cap * 2 : 256;
  while (new_cap <= id) new_cap *= 2;
  GCfunc **nc = (GCfunc **)realloc(ps->cfunc_by_id, (size_t)new_cap * sizeof(GCfunc *));
  if (!nc) return;
  memset(nc + ps->cfunc_cap, 0, (size_t)(new_cap - ps->cfunc_cap) * sizeof(GCfunc *));
  ps->cfunc_by_id = nc;
  ps->cfunc_cap = new_cap;
}

/* Pack any Lua TValue into a 16-byte PzVal without allocating or mutating Lua state. */
static LJ_AINLINE void pz_pack_tv(cTValue *tv, PzVal *out)
{
  if (tvisnil(tv)) {
    out->tag = PZ_TAG_NIL;
    out->aux = 0;
    out->data = 0;
  } else if (tvisnum(tv)) {
    out->tag = PZ_TAG_NUM;
    out->aux = 0;
    out->data = tv->u64;
  } else if (tvisbool(tv)) {
    out->tag = PZ_TAG_BOOL;
    out->aux = 0;
    out->data = boolV(tv) ? 1u : 0u;
  } else if (tvisstr(tv)) {
    GCstr *s = strV(tv);
    out->tag = PZ_TAG_STR;
    out->aux = (int32_t)s->len;
    out->data = (uint64_t)(uintptr_t)strdata(s);
  } else if (tvisudata(tv)) {
    GCudata *ud = udataV(tv);
    if (LJ_LIKELY(ud->unused2 == PZ_UD_JAVA_HANDLE && ud->len >= 8)) {
      const int32_t *payload = (const int32_t *)uddata(ud);
      out->tag = PZ_TAG_USERDATA;
      out->aux = payload[1];
      out->data = (uint64_t)(uint32_t)payload[0];
    } else {
      out->tag = PZ_TAG_SLOW;
      out->aux = 0;
      out->data = 0;
    }
  } else if (tvistab(tv)) {
    int32_t px = tabV(tv)->pz_proxy;
    out->aux = 0;
    if (pz_px_is_proxy(px)) {
      out->tag = PZ_TAG_TABLE_PROXY;
      out->data = (uint64_t)(uint32_t)pz_px_proxy_id(px);
    } else if (pz_px_is_handle(px)) {
      out->tag = PZ_TAG_FOREIGN_TAB;
      out->data = (uint64_t)(uint32_t)pz_px_handle_id(px);
    } else {
      out->tag = PZ_TAG_TABLE_NEW;
      out->data = 0;
    }
  } else if (tvisfunc(tv)) {
    int32_t px = funcV(tv)->c.pz_proxy;
    out->aux = 0;
    if (pz_px_is_handle(px)) {
      out->tag = PZ_TAG_FUNC_JAVA;
      out->data = (uint64_t)(uint32_t)pz_px_handle_id(px);
    } else if (pz_px_is_proxy(px)) {
      out->tag = PZ_TAG_FUNC_PROXY;
      out->data = (uint64_t)(uint32_t)pz_px_proxy_id(px);
    } else {
      out->tag = PZ_TAG_FUNC_NEW;
      out->data = 0;
    }
  } else if (tvisthread(tv)) {
    int32_t px = threadV(tv)->pz_proxy;
    out->aux = 0;
    if (pz_px_is_proxy(px)) {
      out->tag = PZ_TAG_THREAD_PROXY;
      out->data = (uint64_t)(uint32_t)pz_px_proxy_id(px);
    } else {
      out->tag = PZ_TAG_THREAD_NEW;
      out->data = 0;
    }
  } else {
    out->tag = PZ_TAG_SLOW;
    out->aux = 0;
    out->data = 0;
  }
}

/* Safely stores an injected IEEE-754 double into a LuaJIT TValue, canonicalizing NaNs. */
static LJ_AINLINE void pz_setnum(TValue *dst, double val)
{
  setnumV(dst, val);
  if (LJ_UNLIKELY(tvisnan(dst)))
    setnanV(dst);
}

/* Lazy O(1) liveness check for weak handle->GCudata cache (avoids O(N) scan in atomic GC). */
static LJ_AINLINE GCudata *pz_live_udata(global_State *g, PzState *ps, int32_t id)
{
  if (LJ_LIKELY(id >= 0 && id < ps->udata_cap)) {
    GCudata *ud = ps->udata_by_id[id];
    if (LJ_LIKELY(ud != NULL)) {
      if (LJ_LIKELY(!isdead(g, obj2gco(ud)) && !(ud->marked & LJ_GC_FINALIZED))) {
        return ud;
      }
      ps->udata_by_id[id] = NULL;
    }
  }
  return NULL;
}

/* Lazy O(1) liveness check for weak handle->GCfunc cache (avoids O(N) scan in atomic GC). */
static LJ_AINLINE GCfunc *pz_live_cfunc(global_State *g, PzState *ps, int32_t id)
{
  if (LJ_LIKELY(id >= 0 && id < ps->cfunc_cap)) {
    GCfunc *fn = ps->cfunc_by_id[id];
    if (LJ_LIKELY(fn != NULL)) {
      if (LJ_LIKELY(!isdead(g, obj2gco(fn)))) {
        return fn;
      }
      ps->cfunc_by_id[id] = NULL;
    }
  }
  return NULL;
}

/* Push a staged outbound PzVal onto L->top. Caller ensured stack space. */
static LJ_AINLINE void pz_push_val(lua_State *L, PzState *ps, const PzVal *v)
{
  switch (v->tag) {
  case PZ_TAG_NIL:
    setnilV(L->top++);
    break;
  case PZ_TAG_NUM: {
    double d;
    memcpy(&d, &v->data, sizeof(d));
    pz_setnum(L->top++, d);
    break;
  }
  case PZ_TAG_BOOL:
    setboolV(L->top++, v->data != 0);
    break;
  case PZ_TAG_REF: {
    int32_t ref = (int32_t)v->data;
    if (LJ_LIKELY(ref > 0 && ref <= ps->refs_used)) {
      copyTV(L, L->top++, &ps->refs[ref]);
    } else {
      setnilV(L->top++);
    }
    break;
  }
  case PZ_TAG_USERDATA: {
    GCudata *ud = pz_live_udata(G(L), ps, (int32_t)v->data);
    if (LJ_LIKELY(ud != NULL)) {
      setudataV(L, L->top++, ud);
    } else {
      setnilV(L->top++);
    }
    break;
  }
  default:
    setnilV(L->top++);
    break;
  }
}

static int pz_c_dispatch(lua_State *L);

/* Records fn as the canonical C-cache entry for JavaFunction handle_id (weak, checked lazily + pz_on_func_free). */
static void pz_cache_jfunc(PzState *ps, GCfunc *fn, int32_t handle_id)
{
  fn->c.pz_proxy = pz_px_from_handle(handle_id);
  if (handle_id < 0) return;
  pz_ensure_cfunc_cap(ps, handle_id);
  if (handle_id < ps->cfunc_cap) {
    ps->cfunc_by_id[handle_id] = fn;
    if (handle_id > ps->cfunc_max_id) ps->cfunc_max_id = handle_id;
  }
}

/* Returns the cached pz_c_dispatch closure for handle_id, creating and caching it if needed. */
static GCfunc *pz_jfunc(lua_State *L, PzState *ps, int32_t handle_id)
{
  GCfunc *cached = pz_live_cfunc(G(L), ps, handle_id);
  if (LJ_LIKELY(cached != NULL)) {
    return cached;
  }
  lj_gc_check(L);
  GCfunc *fn = lj_func_newC(L, 0, tabref(L->env));
  fn->c.f = pz_c_dispatch;
  pz_cache_jfunc(ps, fn, handle_id);
  return fn;
}

/*
** KahluaTableImpl.rawget semantics: key in cur, then in its direct metatable chain (D16), never
** via __index. key == NULL only scans for a Foreign Table metatable. Returns the value, or NULL
** when absent or when a Foreign Table metatable was hit (*foreign_px then holds its pz_proxy).
*/
static cTValue *pz_raw_chain_get(lua_State *L, GCtab *cur, cTValue *key, int32_t *foreign_px)
{
  *foreign_px = 0;
  if (key) {
    cTValue *v = lj_tab_get(L, cur, key);
    if (!tvisnil(v)) return v;
  }
  GCtab *mt = tabref(cur->metatable);
  for (int hops = 0; mt && hops < PZ_MAX_METATABLE_HOPS; hops++, mt = tabref(mt->metatable)) {
    if (LJ_UNLIKELY(pz_px_is_handle(mt->pz_proxy))) {
      *foreign_px = mt->pz_proxy;
      return NULL;
    }
    if (key) {
      cTValue *v = lj_tab_get(L, mt, key);
      if (!tvisnil(v)) return v;
    }
  }
  return NULL;
}

/* String-key specialization of pz_raw_chain_get: avoids generic lj_tab_get tag dispatch. */
static cTValue *pz_raw_chain_getstr(GCtab *cur, GCstr *ks, int32_t *foreign_px)
{
  *foreign_px = 0;
  if (ks) {
    cTValue *v = lj_tab_getstr(cur, ks);
    if (v && !tvisnil(v)) return v;
  }
  GCtab *mt = tabref(cur->metatable);
  for (int hops = 0; mt && hops < PZ_MAX_METATABLE_HOPS; hops++, mt = tabref(mt->metatable)) {
    if (LJ_UNLIKELY(pz_px_is_handle(mt->pz_proxy))) {
      *foreign_px = mt->pz_proxy;
      return NULL;
    }
    if (ks) {
      cTValue *v = lj_tab_getstr(mt, ks);
      if (v && !tvisnil(v)) return v;
    }
  }
  return NULL;
}

/* Packs a pz_raw_chain_get* result: returns out->tag (>= 0), or -1 with *out = PZ_TAG_FOREIGN_TAB. */
static LJ_AINLINE int32_t pz_pack_raw_result(cTValue *v, int32_t foreign_px, PzVal *out)
{
  if (v) {
    pz_pack_tv(v, out);
    return (int32_t)out->tag;
  }
  if (foreign_px) {
    out->tag = PZ_TAG_FOREIGN_TAB;
    out->aux = 0;
    out->data = (uint64_t)(uint32_t)pz_px_handle_id(foreign_px);
    return -1;
  }
  out->tag = PZ_TAG_NIL;
  return PZ_TAG_NIL;
}

/*
** Lua t[ks] over table-valued __index chains (D16 metatable-chain inheritance). ks == NULL (not
** interned) can only be absent. Returns the value or NULL when absent; sets *slow instead when a
** function __index or a Foreign Table needs the full Lua path.
*/
static cTValue *pz_index_chain_getstr(global_State *g, GCtab *cur, GCstr *ks, int *slow)
{
  GCstr *idx_name = mmname_str(g, MM_index);
  *slow = 0;
  for (int hops = 0; hops < PZ_MAX_METATABLE_HOPS; hops++) {
    if (LJ_UNLIKELY(pz_px_is_handle(cur->pz_proxy))) break;
    if (ks) {
      cTValue *v = lj_tab_getstr(cur, ks);
      if (v && !tvisnil(v)) return v;
    }
    GCtab *mt = tabref(cur->metatable);
    if (!mt || (mt->nomm & (1u << MM_index))) return NULL;
    cTValue *mo = lj_meta_chain_getstr(mt, idx_name, MM_index);
    if (!mo || tvisnil(mo)) return NULL;
    if (!tvistab(mo)) break;
    cur = tabV(mo);
  }
  *slow = 1;
  return NULL;
}

/*
** Shared fused-call tail: pushes errcap, fn and the staged args, then lua_pcall(nargs, nres).
** On LUA_OK with nres == 0 the stack is restored; on error errcap + errObj stay on the stack.
** All args are pushed before the pcall, so re-entrant Java reusing the arg buffer is harmless.
*/
static int pz_pcall_vals(lua_State *L, PzState *ps, cTValue *fn,
                         const PzVal *args, int32_t nargs, int nres)
{
  ptrdiff_t saved_top = savestack(L, L->top);
  lj_state_checkstack(L, (MSize)(nargs + 3));
  int erridx = (int)(L->top - L->base) + 1;
  copyTV(L, L->top++, &ps->errcap);
  copyTV(L, L->top++, fn);
  for (int32_t j = 0; j < nargs; j++) {
    pz_push_val(L, ps, &args[j]);
  }
  int status = lua_pcall(L, nargs, nres, erridx);
  if (LJ_LIKELY(status == LUA_OK) && nres == 0) {
    L->top = restorestack(L, saved_top);
  }
  return status;
}

static LJ_AINLINE int pz_valid_ref(PzState *ps, int32_t ref)
{
  return ref > 0 && ref <= ps->refs_used;
}

static LJ_AINLINE GCtab *pz_ref_tab(PzState *ps, int32_t ref)
{
  if (LJ_UNLIKELY(!pz_valid_ref(ps, ref) || !tvistab(&ps->refs[ref]))) {
    return NULL;
  }
  return tabV(&ps->refs[ref]);
}

static LJ_AINLINE GCstr *pz_ref_str(PzState *ps, int32_t ref)
{
  if (LJ_UNLIKELY(!pz_valid_ref(ps, ref) || !tvisstr(&ps->refs[ref]))) {
    return NULL;
  }
  return strV(&ps->refs[ref]);
}

/* ---- GC & Lifecycle hooks (called by LuaJIT internals) ----------------- */

void pz_gc_mark(global_State *g)
{
  PzState *ps = (PzState *)g->pz_state;
  if (!ps) return;
  if (!tvisnil(&ps->errcap)) lj_gc_marktv_ext(g, &ps->errcap);
  if (!tvisnil(&ps->gcfn)) lj_gc_marktv_ext(g, &ps->gcfn);
  int32_t n = ps->refs_used;
  TValue *refs = ps->refs;
  for (int32_t i = 1; i <= n; i++) {
    if (!tvisnil(&refs[i])) {
      lj_gc_marktv_ext(g, &refs[i]);
    }
  }
}

void pz_gc_clearweak(global_State *g)
{
  PzState *ps = (PzState *)g->pz_state;
  if (!ps) return;
  /* Advance generation before gc_sweepstr so Java's GCstr* decode cache never sees reused addresses. */
  ps->gc_gen++;
  /* Weak udata_by_id and cfunc_by_id are checked lazily via isdead()/LJ_GC_FINALIZED on lookup
  ** and cleared on free in pz_on_udata_free()/pz_on_func_free(), avoiding O(udata_max_id) atomic stalls. */
}

void pz_on_udata_free(global_State *g, GCudata *ud)
{
  if (LJ_LIKELY(ud->unused2 != PZ_UD_JAVA_HANDLE)) return;
  PzState *ps = (PzState *)g->pz_state;
  if (!ps || ud->len < 8) return;
  int32_t id = ((const int32_t *)uddata(ud))[0];
  if (id >= 0 && id < ps->udata_cap && ps->udata_by_id[id] == ud) {
    ps->udata_by_id[id] = NULL;
  }
}

void pz_on_func_free(global_State *g, GCfunc *fn)
{
  if (LJ_LIKELY(!pz_px_is_handle(fn->c.pz_proxy))) return;
  PzState *ps = (PzState *)g->pz_state;
  if (!ps) return;
  int32_t id = pz_px_handle_id(fn->c.pz_proxy);
  if (id >= 0 && id < ps->cfunc_cap && ps->cfunc_by_id[id] == fn) {
    ps->cfunc_by_id[id] = NULL;
  }
}

void pz_destroy(global_State *g)
{
  PzState *ps = (PzState *)g->pz_state;
  if (!ps) return;
  g->pz_state = NULL;
  free(ps->refs);
  free(ps->ref_free);
  free(ps->udata_by_id);
  free(ps->cfunc_by_id);
  free(ps);
}

/* ---- Priority 1: Native C-Closure Upcall Trampoline -------------------- */

static int pz_c_dispatch(lua_State *L)
{
  PzState *ps = pz_of(L);
  GCfunc *fn = curr_func(L);
  int32_t handle_id = pz_px_handle_id(fn->c.pz_proxy);
  int32_t nargs = (int32_t)(L->top - L->base);
  PzCallFrame *cf = NULL;
  int32_t cf_depth = -1;

  if (LJ_LIKELY(ps->depth < PZ_MAX_CALL_DEPTH)) {
    cf_depth = ps->depth++;
    cf = &ps->frames[cf_depth];
    cf->nargs = nargs;
    cf->ret_count = 0;
    cf->ret_aux = 0;
    cTValue *base = L->base;
    if (nargs == 1) {
      pz_pack_tv(base, &cf->args[0]);
    } else if (nargs == 2) {
      pz_pack_tv(base, &cf->args[0]);
      pz_pack_tv(base + 1, &cf->args[1]);
    } else if (nargs > 2) {
      int32_t npack = nargs < PZ_MAX_INLINE_ARGS ? nargs : PZ_MAX_INLINE_ARGS;
      for (int32_t i = 0; i < npack; i++) {
        pz_pack_tv(base + i, &cf->args[i]);
      }
    }
  }

  int32_t state_and_depth = (ps->state_id << 8) | ((cf_depth + 1) & 0xFF);
  int64_t child_l = (L == mainthread(G(L))) ? 0 : (int64_t)(uintptr_t)L;
  int32_t status = ps->dispatch_fn(state_and_depth, handle_id, nargs, child_l);

  if (LJ_LIKELY(cf != NULL)) {
    ps->depth--;
  }

  if (LJ_UNLIKELY(status < 0)) {
    /* Error object was already pushed onto L->top by Java; unwind safely in C. */
    return lua_error(L);
  }

  if (LJ_LIKELY(cf != NULL)) {
    int32_t rc = cf->ret_count;
    if (rc == 0) {
      return 0;
    } else if (rc == 1) {
      lj_state_checkstack(L, 1);
      pz_push_val(L, ps, &cf->ret[0]);
      return 1;
    } else if (rc > 0) {
      lj_state_checkstack(L, (MSize)rc);
      for (int32_t i = 0; i < rc; i++) {
        pz_push_val(L, ps, &cf->ret[i]);
      }
      return rc;
    } else {
      return cf->ret_aux;
    }
  }

  return status;
}

/* Helper exposed to bridge.lua snapshot(): returns javaFunc handleId for JavaFunction C closures. */
static int pz_l_jfid(lua_State *L)
{
  if (L->base < L->top && tvisfunc(L->base)) {
    GCfunc *fn = funcV(L->base);
    if (iscfunc(fn) && pz_px_is_handle(fn->c.pz_proxy)) {
      setnumV(L->top++, (lua_Number)pz_px_handle_id(fn->c.pz_proxy));
      return 1;
    }
  }
  setnilV(L->top++);
  return 1;
}

/* ---- Priority 5: FFI-Traceable Leaf Java Call Trampolines -------------- */

static PzLeaf0dFn g_leaf_0d = NULL;
static PzLeaf1dFn g_leaf_1d = NULL;
static PzLeaf2dFn g_leaf_2d = NULL;
static PzLeaf4dFn g_leaf_4d = NULL;
static PzLeaf0bFn g_leaf_0b = NULL;
static PzLeafS1dFn g_leaf_s1d = NULL;
static PzLeafS2dFn g_leaf_s2d = NULL;
static PzLeafS3dFn g_leaf_s3d = NULL;
static PzLeafV1dFn g_leaf_v1d = NULL;
static PzLeafV2dFn g_leaf_v2d = NULL;
static PzLeafV3dFn g_leaf_v3d = NULL;
static PzLeafV1bFn g_leaf_v1b = NULL;

LUA_API void pz_set_leaf_stubs(PzLeaf0dFn f0d, PzLeaf1dFn f1d, PzLeaf2dFn f2d,
                               PzLeaf4dFn f4d, PzLeaf0bFn f0b,
                               PzLeafS1dFn fs1d, PzLeafS2dFn fs2d, PzLeafS3dFn fs3d)
{
  g_leaf_0d = f0d;
  g_leaf_1d = f1d;
  g_leaf_2d = f2d;
  g_leaf_4d = f4d;
  g_leaf_0b = f0b;
  g_leaf_s1d = fs1d;
  g_leaf_s2d = fs2d;
  g_leaf_s3d = fs3d;
}

LUA_API void pz_set_leaf_void_stubs(PzLeafV1dFn fv1d, PzLeafV2dFn fv2d,
                                    PzLeafV3dFn fv3d, PzLeafV1bFn fv1b)
{
  g_leaf_v1d = fv1d;
  g_leaf_v2d = fv2d;
  g_leaf_v3d = fv3d;
  g_leaf_v1b = fv1b;
}

/* Called directly from JIT-compiled LuaJIT FFI traces; ud points to GCudata payload {id, gen}. */
static LJ_AINLINE int pz_is_java_udata(const int32_t *ud)
{
  const GCudata *gcu = ((const GCudata *)ud) - 1;
  return gcu->unused2 == PZ_UD_JAVA_HANDLE && gcu->len >= 8;
}

static LJ_AINLINE double pz_qnan(void)
{
  uint64_t bits = 0x7ff8000000000000ULL;
  double d;
  memcpy(&d, &bits, sizeof(d));
  return d;
}

LUA_API double pz_leaf_call_0d(int32_t leaf_id, const int32_t *ud)
{
  if (LJ_UNLIKELY(!pz_is_java_udata(ud))) return pz_qnan();
  return g_leaf_0d(leaf_id, ud[0]);
}

LUA_API double pz_leaf_call_1d(int32_t leaf_id, const int32_t *ud, double a0)
{
  if (LJ_UNLIKELY(!pz_is_java_udata(ud))) return pz_qnan();
  return g_leaf_1d(leaf_id, ud[0], a0);
}

LUA_API double pz_leaf_call_2d(int32_t leaf_id, const int32_t *ud, double a0, double a1)
{
  if (LJ_UNLIKELY(!pz_is_java_udata(ud))) return pz_qnan();
  return g_leaf_2d(leaf_id, ud[0], a0, a1);
}

LUA_API double pz_leaf_call_4d(int32_t leaf_id, const int32_t *ud,
                               double a0, double a1, double a2, double a3)
{
  if (LJ_UNLIKELY(!pz_is_java_udata(ud))) return pz_qnan();
  return g_leaf_4d(leaf_id, ud[0], a0, a1, a2, a3);
}

LUA_API int32_t pz_leaf_call_0b(int32_t leaf_id, const int32_t *ud)
{
  if (LJ_UNLIKELY(!pz_is_java_udata(ud))) return -1;
  return g_leaf_0b(leaf_id, ud[0]);
}

LUA_API double pz_leaf_call_s1d(int32_t leaf_id, double a0)
{
  return g_leaf_s1d(leaf_id, a0);
}

LUA_API double pz_leaf_call_s2d(int32_t leaf_id, double a0, double a1)
{
  return g_leaf_s2d(leaf_id, a0, a1);
}

LUA_API double pz_leaf_call_s3d(int32_t leaf_id, double a0, double a1, double a2)
{
  return g_leaf_s3d(leaf_id, a0, a1, a2);
}

LUA_API int32_t pz_leaf_call_v1d(int32_t leaf_id, const int32_t *ud, double a0)
{
  if (LJ_UNLIKELY(!pz_is_java_udata(ud))) return -1;
  return g_leaf_v1d(leaf_id, ud[0], a0);
}

LUA_API int32_t pz_leaf_call_v2d(int32_t leaf_id, const int32_t *ud, double a0, double a1)
{
  if (LJ_UNLIKELY(!pz_is_java_udata(ud))) return -1;
  return g_leaf_v2d(leaf_id, ud[0], a0, a1);
}

LUA_API int32_t pz_leaf_call_v3d(int32_t leaf_id, const int32_t *ud, double a0, double a1, double a2)
{
  if (LJ_UNLIKELY(!pz_is_java_udata(ud))) return -1;
  return g_leaf_v3d(leaf_id, ud[0], a0, a1, a2);
}

LUA_API int32_t pz_leaf_call_v1b(int32_t leaf_id, const int32_t *ud, int32_t a0)
{
  if (LJ_UNLIKELY(!pz_is_java_udata(ud))) return -1;
  return g_leaf_v1b(leaf_id, ud[0], a0);
}

/* Pushes a 12-element table of lightuserdata pointers to pz_leaf_call_* for bridge.lua ffi.cast. */
LUA_API void pz_push_leaf_ptrs(lua_State *L)
{
  lj_state_checkstack(L, 3);
  lua_createtable(L, 12, 0);
  lua_pushlightuserdata(L, (void *)(uintptr_t)pz_leaf_call_0d);  lua_rawseti(L, -2, 1);
  lua_pushlightuserdata(L, (void *)(uintptr_t)pz_leaf_call_1d);  lua_rawseti(L, -2, 2);
  lua_pushlightuserdata(L, (void *)(uintptr_t)pz_leaf_call_2d);  lua_rawseti(L, -2, 3);
  lua_pushlightuserdata(L, (void *)(uintptr_t)pz_leaf_call_4d);  lua_rawseti(L, -2, 4);
  lua_pushlightuserdata(L, (void *)(uintptr_t)pz_leaf_call_0b);  lua_rawseti(L, -2, 5);
  lua_pushlightuserdata(L, (void *)(uintptr_t)pz_leaf_call_s1d); lua_rawseti(L, -2, 6);
  lua_pushlightuserdata(L, (void *)(uintptr_t)pz_leaf_call_s2d); lua_rawseti(L, -2, 7);
  lua_pushlightuserdata(L, (void *)(uintptr_t)pz_leaf_call_s3d); lua_rawseti(L, -2, 8);
  lua_pushlightuserdata(L, (void *)(uintptr_t)pz_leaf_call_v1d); lua_rawseti(L, -2, 9);
  lua_pushlightuserdata(L, (void *)(uintptr_t)pz_leaf_call_v2d); lua_rawseti(L, -2, 10);
  lua_pushlightuserdata(L, (void *)(uintptr_t)pz_leaf_call_v3d); lua_rawseti(L, -2, 11);
  lua_pushlightuserdata(L, (void *)(uintptr_t)pz_leaf_call_v1b); lua_rawseti(L, -2, 12);
}

/* Marks the Lua/C closure at stack idx as the canonical 1:1 Lua function for JavaFunction handle_id. */
LUA_API void pz_cache_javafunc_at(lua_State *L, int32_t idx, int32_t handle_id)
{
  cTValue *tv = pz_idx2adr(L, idx);
  if (tvisfunc(tv) && handle_id >= 0) {
    pz_cache_jfunc(pz_of(L), funcV(tv), handle_id);
  }
}

/* Pushes a fresh raw pz_c_dispatch C closure (not stored in cfunc_by_id) as leaf fallback. */
LUA_API void pz_push_raw_cdispatch(lua_State *L, int32_t handle_id)
{
  lj_state_checkstack(L, 1);
  lj_gc_check(L);
  GCfunc *fn = lj_func_newC(L, 0, tabref(L->env));
  fn->c.f = pz_c_dispatch;
  fn->c.pz_proxy = pz_px_from_handle(handle_id);
  setfuncV(L, L->top++, fn);
}

/* ---- Exported LUA_API surface ------------------------------------------ */

LUA_API void *pz_init(lua_State *L, PzDispatchFn dispatch_fn, int32_t state_id)
{
  global_State *g = G(L);
  PzState *ps = (PzState *)g->pz_state;
  if (!ps) {
    ps = (PzState *)calloc(1, sizeof(PzState));
    if (!ps) return NULL;
    ps->refs_cap = 256;
    ps->refs = (TValue *)malloc((size_t)ps->refs_cap * sizeof(TValue));
    ps->ref_free = (int32_t *)malloc((size_t)ps->refs_cap * sizeof(int32_t));
    for (int32_t i = 0; i < ps->refs_cap; i++) setnilV(&ps->refs[i]);
    ps->udata_cap = 256;
    ps->udata_by_id = (GCudata **)calloc((size_t)ps->udata_cap, sizeof(GCudata *));
    ps->udata_max_id = -1;
    ps->cfunc_cap = 256;
    ps->cfunc_by_id = (GCfunc **)calloc((size_t)ps->cfunc_cap, sizeof(GCfunc *));
    ps->cfunc_max_id = -1;
    setnilV(&ps->errcap);
    setnilV(&ps->gcfn);
    g->pz_state = ps;
  }
  ps->dispatch_fn = dispatch_fn;
  ps->state_id = state_id;
  return ps;
}

LUA_API void *pz_frames_base(lua_State *L)
{
  PzState *ps = pz_of(L);
  return ps ? (void *)&ps->frames[0] : NULL;
}

LUA_API void *pz_gc_gen_ptr(lua_State *L)
{
  PzState *ps = pz_of(L);
  return ps ? (void *)&ps->gc_gen : NULL;
}

LUA_API void pz_push_jfid_helper(lua_State *L)
{
  lj_state_checkstack(L, 1);
  GCfunc *fn = lj_func_newC(L, 0, tabref(L->env));
  fn->c.f = pz_l_jfid;
  setfuncV(L, L->top++, fn);
}

LUA_API void pz_set_errcap(lua_State *L, int32_t errcap_ref)
{
  PzState *ps = pz_of(L);
  if (errcap_ref > 0 && errcap_ref <= ps->refs_used) {
    ps->errcap = ps->refs[errcap_ref];
  } else {
    setnilV(&ps->errcap);
  }
}

LUA_API void pz_set_gcfn(lua_State *L, int32_t gcfn_ref)
{
  PzState *ps = pz_of(L);
  if (gcfn_ref > 0 && gcfn_ref <= ps->refs_used) {
    ps->gcfn = ps->refs[gcfn_ref];
  } else {
    setnilV(&ps->gcfn);
  }
}

/* ---- Flat Ref Table ---------------------------------------------------- */

LUA_API int32_t pz_ref_pop(lua_State *L)
{
  PzState *ps = pz_of(L);
  if (L->top <= L->base) return 0;
  cTValue *tv = --L->top;
  return pz_ref_alloc(ps, tv);
}

LUA_API void pz_push_ref(lua_State *L, int32_t ref)
{
  PzState *ps = pz_of(L);
  lj_state_checkstack(L, 1);
  if (LJ_LIKELY(ref > 0 && ref <= ps->refs_used)) {
    copyTV(L, L->top++, &ps->refs[ref]);
  } else {
    setnilV(L->top++);
  }
}

/* Critical-safe: pure array slot clear + pre-sized free stack push. */
LUA_API void pz_unref(lua_State *L, int32_t ref)
{
  PzState *ps = pz_of(L);
  if (LJ_LIKELY(ref > 0 && ref <= ps->refs_used && !tvisnil(&ps->refs[ref]))) {
    setnilV(&ps->refs[ref]);
    if (LJ_LIKELY(ps->ref_free_top < ps->refs_cap)) {
      ps->ref_free[ps->ref_free_top++] = ref;
    }
  }
}

/* Critical-safe: clears obj->pz_proxy if it still matches expected_proxy_id, then unrefs. */
LUA_API void pz_unref_proxy(lua_State *L, int32_t ref, int32_t expected_proxy_id)
{
  PzState *ps = pz_of(L);
  if (LJ_UNLIKELY(ref <= 0 || ref > ps->refs_used)) return;
  cTValue *tv = &ps->refs[ref];
  int32_t want = pz_px_from_proxy(expected_proxy_id);
  if (tvistab(tv)) {
    if (tabV(tv)->pz_proxy == want) tabV(tv)->pz_proxy = 0;
  } else if (tvisfunc(tv)) {
    if (funcV(tv)->c.pz_proxy == want) funcV(tv)->c.pz_proxy = 0;
  } else if (tvisthread(tv)) {
    if (threadV(tv)->pz_proxy == want) threadV(tv)->pz_proxy = 0;
  }
  pz_unref(L, ref);
}

/* Critical-safe: fast stack shrink (no grow). */
LUA_API void pz_pop_to(lua_State *L, int32_t base)
{
  TValue *t = L->base + base;
  if (t < L->top) L->top = t;
}

/* ---- Direct Proxy & Foreign Metadata ----------------------------------- */

/* Critical-safe: returns pz_proxy at stack idx (0=unproxied, >0=proxyId+1, <0=~handleId). */
LUA_API int32_t pz_get_proxy_at(lua_State *L, int32_t idx)
{
  cTValue *tv = pz_idx2adr(L, idx);
  if (tvistab(tv)) return tabV(tv)->pz_proxy;
  if (tvisfunc(tv)) return funcV(tv)->c.pz_proxy;
  if (tvisthread(tv)) return threadV(tv)->pz_proxy;
  return 0;
}

/* Critical-safe: marks a front table with ~foreign_handle_id. */
LUA_API void pz_mark_foreign_table(lua_State *L, int32_t idx, int32_t foreign_handle_id)
{
  cTValue *tv = pz_idx2adr(L, idx);
  if (tvistab(tv)) {
    tabV(tv)->pz_proxy = pz_px_from_handle(foreign_handle_id);
  }
}

/*
** Wraps the Lua GCobj at stack idx into ps->refs:
**   - If already proxied (pz_proxy > 0), returns -(pz_proxy) without allocating a ref.
**   - Otherwise sets pz_proxy = new_proxy_id + 1, allocates a ref, and returns ref (> 0).
**   - If overwrite_dead != 0, replaces a stale pz_proxy (when Java WeakRef was collected).
*/
LUA_API int32_t pz_wrap_at(lua_State *L, int32_t idx, int32_t new_proxy_id, int32_t overwrite_dead)
{
  PzState *ps = pz_of(L);
  cTValue *tv = pz_idx2adr(L, idx);
  int32_t *pxp = NULL;
  if (tvistab(tv)) pxp = &tabV(tv)->pz_proxy;
  else if (tvisfunc(tv)) pxp = &funcV(tv)->c.pz_proxy;
  else if (tvisthread(tv)) pxp = &threadV(tv)->pz_proxy;
  else return 0;

  if (!overwrite_dead && pz_px_is_proxy(*pxp)) {
    return -(*pxp);
  }
  int32_t ref = pz_ref_alloc(ps, tv);
  if (ref > 0) {
    *pxp = pz_px_from_proxy(new_proxy_id);
  }
  return ref;
}

/* Creates a new empty Lua table, marks it with new_proxy_id, stores in ps->refs, returns ref. */
LUA_API int32_t pz_new_table_proxy(lua_State *L, int32_t new_proxy_id)
{
  PzState *ps = pz_of(L);
  lj_gc_check(L);
  GCtab *t = lj_tab_new(L, 0, 0);
  t->pz_proxy = pz_px_from_proxy(new_proxy_id);
  TValue tv;
  settabV(L, &tv, t);
  return pz_ref_alloc(ps, &tv);
}

/* ---- JavaFunction & Userdata C Caches ---------------------------------- */

LUA_API int32_t pz_push_cached_javafunc(lua_State *L, int32_t handle_id)
{
  GCfunc *fn = pz_live_cfunc(G(L), pz_of(L), handle_id);
  if (LJ_LIKELY(fn != NULL)) {
    lj_state_checkstack(L, 1);
    setfuncV(L, L->top++, fn);
    return 1;
  }
  return 0;
}

LUA_API void pz_push_javafunc(lua_State *L, int32_t handle_id)
{
  lj_state_checkstack(L, 1);
  GCfunc *fn = pz_jfunc(L, pz_of(L), handle_id);
  setfuncV(L, L->top++, fn);
}

LUA_API int32_t pz_push_cached_userdata(lua_State *L, int32_t handle_id)
{
  GCudata *ud = pz_live_udata(G(L), pz_of(L), handle_id);
  if (LJ_LIKELY(ud != NULL)) {
    lj_state_checkstack(L, 1);
    setudataV(L, L->top++, ud);
    return 1;
  }
  return 0;
}

/* Allocates a Java-handle GCudata, attaches mt_ref (ensuring __gc if requested), caches & pushes. */
LUA_API void pz_new_userdata_cached(lua_State *L, int32_t handle_id, int32_t gen,
                                    int32_t mt_ref, int32_t ensure_gc)
{
  PzState *ps = pz_of(L);
  lj_state_checkstack(L, 1);
  lj_gc_check(L);
  GCudata *ud = lj_udata_new(L, 8, tabref(L->env));
  ud->unused2 = PZ_UD_JAVA_HANDLE;
  int32_t *payload = (int32_t *)uddata(ud);
  payload[0] = handle_id;
  payload[1] = gen;

  if (mt_ref > 0 && mt_ref <= ps->refs_used && tvistab(&ps->refs[mt_ref])) {
    GCtab *mt = tabV(&ps->refs[mt_ref]);
    if (ensure_gc && !tvisnil(&ps->gcfn)) {
      GCstr *gckey = mmname_str(G(L), MM_gc);
      cTValue *cur = lj_tab_getstr(mt, gckey);
      if (!cur || tvisnil(cur)) {
        TValue *slot = lj_tab_setstr(L, mt, gckey);
        copyTV(L, slot, &ps->gcfn);
        mt->nomm = 0;
        lj_gc_barriert(L, mt, slot);
      }
    }
    setgcref(ud->metatable, obj2gco(mt));
    lj_gc_objbarrier(L, ud, mt);
  }

  if (handle_id >= 0) {
    pz_ensure_udata_cap(ps, handle_id);
    if (handle_id < ps->udata_cap) {
      ps->udata_by_id[handle_id] = ud;
      if (handle_id > ps->udata_max_id) ps->udata_max_id = handle_id;
    }
  }
  setudataV(L, L->top++, ud);
}

/* Critical-safe: returns table_ref's direct metatable into *out and returns out->tag. */
LUA_API int32_t pz_get_metatable(lua_State *L, int32_t table_ref, PzVal *out)
{
  PzState *ps = pz_of(L);
  GCtab *t = pz_ref_tab(ps, table_ref);
  GCtab *mt = t ? tabref(t->metatable) : NULL;
  if (!mt) {
    out->tag = PZ_TAG_NIL;
    out->aux = 0;
    out->data = 0;
    return PZ_TAG_NIL;
  }
  int32_t px = mt->pz_proxy;
  out->aux = 0;
  if (pz_px_is_proxy(px)) {
    out->tag = PZ_TAG_TABLE_PROXY;
    out->data = (uint64_t)(uint32_t)pz_px_proxy_id(px);
  } else if (pz_px_is_handle(px)) {
    out->tag = PZ_TAG_FOREIGN_TAB;
    out->data = (uint64_t)(uint32_t)pz_px_handle_id(px);
  } else {
    out->tag = PZ_TAG_TABLE_NEW;
    out->data = 0;
  }
  return (int32_t)out->tag;
}

/* ---- Priority 3: Critical-Safe Table Read Helpers ---------------------- */

/* Critical-safe: rawget(table, key) without metatable walk (for TableDelegate.get). Returns out->tag. */
LUA_API int32_t pz_rawget_str_direct(lua_State *L, int32_t table_ref,
                                     const char *key, int32_t key_len, PzVal *out)
{
  PzState *ps = pz_of(L);
  if (LJ_UNLIKELY(table_ref <= 0 || table_ref > ps->refs_used || !tvistab(&ps->refs[table_ref]))) {
    out->tag = PZ_TAG_NIL;
    return PZ_TAG_NIL;
  }
  GCstr *ks = lj_str_find_interned(G(L), key, (size_t)key_len);
  if (!ks) {
    out->tag = PZ_TAG_NIL;
    return PZ_TAG_NIL;
  }
  cTValue *v = lj_tab_getstr(tabV(&ps->refs[table_ref]), ks);
  if (v && !tvisnil(v)) {
    pz_pack_tv(v, out);
    return (int32_t)out->tag;
  }
  out->tag = PZ_TAG_NIL;
  return PZ_TAG_NIL;
}

/* Critical-safe: pz_rawget_str_direct for a pinned string ref. Returns out->tag. */
LUA_API int32_t pz_rawget_strref(lua_State *L, int32_t table_ref, int32_t key_ref, PzVal *out)
{
  PzState *ps = pz_of(L);
  GCtab *t = pz_ref_tab(ps, table_ref);
  GCstr *ks = pz_ref_str(ps, key_ref);
  cTValue *v = t && ks ? lj_tab_getstr(t, ks) : NULL;
  if (v && !tvisnil(v)) {
    pz_pack_tv(v, out);
    return (int32_t)out->tag;
  }
  out->tag = PZ_TAG_NIL;
  return PZ_TAG_NIL;
}

/*
** Critical-safe: KahluaTableImpl.rawget(String) with metatable-chain fallback.
** Returns out->tag (>= 0) when *out holds the value (or *_NEW), or -1 when a Foreign Table
** metatable was encountered (out->tag = PZ_TAG_FOREIGN_TAB, out->data = foreignHandleId).
*/
LUA_API int32_t pz_rawget_str_mt(lua_State *L, int32_t table_ref,
                                 const char *key, int32_t key_len, PzVal *out)
{
  GCtab *cur = pz_ref_tab(pz_of(L), table_ref);
  if (LJ_UNLIKELY(!cur)) {
    out->tag = PZ_TAG_NIL;
    return PZ_TAG_NIL;
  }
  /* A key not interned in Lua cannot be in any Lua table: only a Foreign Table mt could hold it. */
  GCstr *ks = lj_str_find_interned(G(L), key, (size_t)key_len);
  int32_t foreign_px;
  cTValue *v = pz_raw_chain_getstr(cur, ks, &foreign_px);
  return pz_pack_raw_result(v, foreign_px, out);
}

/* Critical-safe: KahluaTableImpl.rawget(int) with metatable-chain fallback. */
LUA_API int32_t pz_rawget_int_mt(lua_State *L, int32_t table_ref, int32_t key, PzVal *out)
{
  GCtab *cur = pz_ref_tab(pz_of(L), table_ref);
  if (LJ_UNLIKELY(!cur)) {
    out->tag = PZ_TAG_NIL;
    return PZ_TAG_NIL;
  }
  TValue k;
  setnumV(&k, (lua_Number)key);
  int32_t foreign_px;
  cTValue *v = pz_raw_chain_get(L, cur, &k, &foreign_px);
  return pz_pack_raw_result(v, foreign_px, out);
}

/*
** Critical-safe: Lua t[key] lookup (for KahluaThread.tableget / UIManager.tableget).
** Walks table-valued __index chains (honouring D16 metatable-chain inheritance).
** Returns out->tag (PZ_TAG_SLOW if __index is a function or a Foreign Table is hit).
*/
LUA_API int32_t pz_table_get_str(lua_State *L, int32_t table_ref,
                                 const char *key, int32_t key_len, PzVal *out)
{
  GCtab *cur = pz_ref_tab(pz_of(L), table_ref);
  if (LJ_UNLIKELY(!cur)) {
    out->tag = PZ_TAG_SLOW;
    return PZ_TAG_SLOW;
  }
  int slow;
  cTValue *v = pz_index_chain_getstr(G(L), cur, lj_str_find_interned(G(L), key, (size_t)key_len), &slow);
  if (slow) {
    out->tag = PZ_TAG_SLOW;
    return PZ_TAG_SLOW;
  } else if (v) {
    pz_pack_tv(v, out);
    return (int32_t)out->tag;
  }
  out->tag = PZ_TAG_NIL;
  return PZ_TAG_NIL;
}

/* Critical-safe: rawget(table, pinnedStrRef) with metatable-chain fallback (same results as pz_rawget_str_mt). */
LUA_API int32_t pz_rawget_strref_mt(lua_State *L, int32_t table_ref, int32_t key_ref, PzVal *out)
{
  PzState *ps = pz_of(L);
  GCtab *cur = pz_ref_tab(ps, table_ref);
  GCstr *ks = pz_ref_str(ps, key_ref);
  if (LJ_UNLIKELY(!cur || !ks)) {
    out->tag = PZ_TAG_NIL;
    return PZ_TAG_NIL;
  }
  int32_t foreign_px;
  cTValue *v = pz_raw_chain_getstr(cur, ks, &foreign_px);
  return pz_pack_raw_result(v, foreign_px, out);
}

/* Critical-safe: Lua t[pinnedStrRef] table __index chain walk (same results as pz_table_get_str). */
LUA_API int32_t pz_table_get_strref(lua_State *L, int32_t table_ref, int32_t key_ref, PzVal *out)
{
  PzState *ps = pz_of(L);
  GCtab *cur = pz_ref_tab(ps, table_ref);
  GCstr *ks = pz_ref_str(ps, key_ref);
  if (LJ_UNLIKELY(!cur || !ks)) {
    out->tag = PZ_TAG_SLOW;
    return PZ_TAG_SLOW;
  }
  int slow;
  cTValue *v = pz_index_chain_getstr(G(L), cur, ks, &slow);
  if (slow) {
    out->tag = PZ_TAG_SLOW;
    return PZ_TAG_SLOW;
  } else if (v) {
    pz_pack_tv(v, out);
    return (int32_t)out->tag;
  }
  out->tag = PZ_TAG_NIL;
  return PZ_TAG_NIL;
}

/* Critical-safe: O(1) empty check without touching Lua stack. */
LUA_API int32_t pz_table_isempty(lua_State *L, int32_t table_ref)
{
  PzState *ps = pz_of(L);
  if (LJ_UNLIKELY(table_ref <= 0 || table_ref > ps->refs_used || !tvistab(&ps->refs[table_ref]))) {
    return 1;
  }
  GCtab *t = tabV(&ps->refs[table_ref]);
  uint32_t asize = t->asize;
  if (asize > 0) {
    cTValue *arr = tvref(t->array);
    for (uint32_t i = 0; i < asize; i++) {
      if (!tvisnil(&arr[i])) return 0;
    }
  }
  if (t->hmask > 0) {
    Node *node = noderef(t->node);
    uint32_t hmask = t->hmask;
    for (uint32_t i = 0; i <= hmask; i++) {
      if (!tvisnil(&node[i].val)) return 0;
    }
  }
  return 1;
}

/* Critical-safe: direct entry count without lua_next loop. */
LUA_API int32_t pz_table_size(lua_State *L, int32_t table_ref)
{
  PzState *ps = pz_of(L);
  if (LJ_UNLIKELY(table_ref <= 0 || table_ref > ps->refs_used || !tvistab(&ps->refs[table_ref]))) {
    return 0;
  }
  GCtab *t = tabV(&ps->refs[table_ref]);
  int32_t count = 0;
  uint32_t asize = t->asize;
  if (asize > 0) {
    cTValue *arr = tvref(t->array);
    for (uint32_t i = 0; i < asize; i++) {
      if (!tvisnil(&arr[i])) count++;
    }
  }
  if (t->hmask > 0) {
    Node *node = noderef(t->node);
    uint32_t hmask = t->hmask;
    for (uint32_t i = 0; i <= hmask; i++) {
      if (!tvisnil(&node[i].val)) count++;
    }
  }
  return count;
}

/* ---- Priority 3: Fused Rawset Helpers (non-critical: may alloc/rehash) -- */

LUA_API void pz_rawset_str_num(lua_State *L, int32_t table_ref,
                               const char *key, int32_t key_len, double val)
{
  PzState *ps = pz_of(L);
  GCtab *t = pz_ref_tab(ps, table_ref);
  if (LJ_UNLIKELY(!t)) return;
  GCstr *ks = lj_str_new(L, key, (size_t)key_len);
  TValue *slot = lj_tab_setstr(L, t, ks);
  pz_setnum(slot, val);
  t->nomm = 0;
  lj_gc_anybarriert(L, t);
}

LUA_API void pz_rawset_str_bool(lua_State *L, int32_t table_ref,
                                const char *key, int32_t key_len, int32_t val)
{
  PzState *ps = pz_of(L);
  GCtab *t = pz_ref_tab(ps, table_ref);
  if (LJ_UNLIKELY(!t)) return;
  GCstr *ks = lj_str_new(L, key, (size_t)key_len);
  TValue *slot = lj_tab_setstr(L, t, ks);
  setboolV(slot, val != 0);
  t->nomm = 0;
  lj_gc_anybarriert(L, t);
}

LUA_API void pz_rawset_str_nil(lua_State *L, int32_t table_ref,
                               const char *key, int32_t key_len)
{
  PzState *ps = pz_of(L);
  GCtab *t = pz_ref_tab(ps, table_ref);
  if (LJ_UNLIKELY(!t)) return;
  GCstr *ks = lj_str_find_interned(G(L), key, (size_t)key_len);
  if (!ks) return;
  TValue *slot = (TValue *)lj_tab_getstr(t, ks);
  if (slot && !tvisnil(slot)) {
    setnilV(slot);
    t->nomm = 0;
  }
}

LUA_API void pz_rawset_str_str(lua_State *L, int32_t table_ref,
                               const char *key, int32_t key_len,
                               const char *val, int32_t val_len)
{
  PzState *ps = pz_of(L);
  GCtab *t = pz_ref_tab(ps, table_ref);
  if (LJ_UNLIKELY(!t)) return;
  /* Anchor ks on Lua stack in case second lj_str_new triggers GC! */
  lj_state_checkstack(L, 1);
  GCstr *ks = lj_str_new(L, key, (size_t)key_len);
  setstrV(L, L->top++, ks);
  GCstr *vs = lj_str_new(L, val, (size_t)val_len);
  L->top--;
  TValue *slot = lj_tab_setstr(L, t, ks);
  setstrV(L, slot, vs);
  t->nomm = 0;
  lj_gc_anybarriert(L, t);
}

LUA_API void pz_rawset_str_ref(lua_State *L, int32_t table_ref,
                               const char *key, int32_t key_len, int32_t val_ref)
{
  PzState *ps = pz_of(L);
  GCtab *t = pz_ref_tab(ps, table_ref);
  if (LJ_UNLIKELY(!t || val_ref <= 0 || val_ref > ps->refs_used)) return;
  GCstr *ks = lj_str_new(L, key, (size_t)key_len);
  TValue *slot = lj_tab_setstr(L, t, ks);
  copyTV(L, slot, &ps->refs[val_ref]);
  t->nomm = 0;
  lj_gc_anybarriert(L, t);
}

LUA_API void pz_rawset_str_jfunc(lua_State *L, int32_t table_ref,
                                 const char *key, int32_t key_len, int32_t handle_id)
{
  PzState *ps = pz_of(L);
  GCtab *t = pz_ref_tab(ps, table_ref);
  if (LJ_UNLIKELY(!t)) return;
  GCfunc *fn = pz_jfunc(L, ps, handle_id);
  /* Anchor fn on stack across lj_str_new. */
  lj_state_checkstack(L, 1);
  setfuncV(L, L->top++, fn);
  GCstr *ks = lj_str_new(L, key, (size_t)key_len);
  L->top--;
  TValue *slot = lj_tab_setstr(L, t, ks);
  setfuncV(L, slot, fn);
  t->nomm = 0;
  lj_gc_anybarriert(L, t);
}

/* Interns a string and pins it in ps->refs so hot repeated key lookups skip hashing. */
LUA_API int32_t pz_intern_str_ref(lua_State *L, const char *key, int32_t key_len)
{
  PzState *ps = pz_of(L);
  GCstr *ks = lj_str_new(L, key, (size_t)key_len);
  TValue tv;
  setstrV(L, &tv, ks);
  return pz_ref_alloc(ps, &tv);
}

LUA_API void pz_rawset_int_num(lua_State *L, int32_t table_ref, int32_t key, double val)
{
  PzState *ps = pz_of(L);
  GCtab *t = pz_ref_tab(ps, table_ref);
  if (LJ_UNLIKELY(!t)) return;
  TValue *slot = lj_tab_setint(L, t, key);
  pz_setnum(slot, val);
  lj_gc_anybarriert(L, t);
}

LUA_API void pz_rawset_int_nil(lua_State *L, int32_t table_ref, int32_t key)
{
  PzState *ps = pz_of(L);
  GCtab *t = pz_ref_tab(ps, table_ref);
  if (LJ_UNLIKELY(!t)) return;
  TValue *slot = (TValue *)lj_tab_getint(t, key);
  if (slot && !tvisnil(slot)) {
    setnilV(slot);
  }
}

/* ---- Fused Java -> Lua pcallVoid / pcallBool / Event batch ------------- */

/* Fused pcallVoid(fn). Returns LUA_OK, a Lua error status (errcap + errObj on stack), or PZ_FALLBACK. */
LUA_API int32_t pz_pcall_void_0(lua_State *L, int32_t fn_ref)
{
  PzState *ps = pz_of(L);
  if (LJ_UNLIKELY(!pz_valid_ref(ps, fn_ref))) return PZ_FALLBACK;
  return pz_pcall_vals(L, ps, &ps->refs[fn_ref], NULL, 0, 0);
}

/* Fused pcallVoid(fn, ref). Same results as pz_pcall_void_0. */
LUA_API int32_t pz_pcall_void_1_ref(lua_State *L, int32_t fn_ref, int32_t arg0_ref)
{
  PzState *ps = pz_of(L);
  if (LJ_UNLIKELY(!pz_valid_ref(ps, fn_ref) || !pz_valid_ref(ps, arg0_ref))) return PZ_FALLBACK;
  PzVal arg;
  arg.tag = PZ_TAG_REF;
  arg.data = (uint64_t)(uint32_t)arg0_ref;
  return pz_pcall_vals(L, ps, &ps->refs[fn_ref], &arg, 1, 0);
}

/* Fused pcallVoid for 0..PZ_MAX_CALL_ARGS inline PzVal args. Same results as pz_pcall_void_0. */
LUA_API int32_t pz_pcall_void_args(lua_State *L, int32_t fn_ref, const PzVal *args, int32_t nargs)
{
  PzState *ps = pz_of(L);
  if (LJ_UNLIKELY(!pz_valid_ref(ps, fn_ref) || nargs < 0 || nargs > PZ_MAX_CALL_ARGS)) {
    return PZ_FALLBACK;
  }
  return pz_pcall_vals(L, ps, &ps->refs[fn_ref], args, nargs, 0);
}

/* Fused pcallBoolean for 0..PZ_MAX_CALL_ARGS inline PzVal args. Returns PZ_BOOL_* or PZ_FALLBACK. */
LUA_API int32_t pz_pcall_bool_args(lua_State *L, int32_t fn_ref, const PzVal *args, int32_t nargs)
{
  PzState *ps = pz_of(L);
  if (LJ_UNLIKELY(!pz_valid_ref(ps, fn_ref) || nargs < 0 || nargs > PZ_MAX_CALL_ARGS)) {
    return PZ_FALLBACK;
  }
  if (LJ_UNLIKELY(pz_pcall_vals(L, ps, &ps->refs[fn_ref], args, nargs, 1) != LUA_OK)) {
    return PZ_BOOL_ERROR;
  }
  cTValue *res = L->top - 1;
  int32_t out = tvisbool(res) ? (boolV(res) ? PZ_BOOL_TRUE : PZ_BOOL_FALSE) : PZ_BOOL_OTHER;
  L->top -= 2;  /* result + errcap */
  return out;
}

/* True if fn is a Lua function with an empty body. proto_bc()[0] is the FUNCF/FUNCV header, [1] the first instruction. */
static LJ_AINLINE int pz_is_empty_lua(global_State *g, cTValue *fn)
{
  if (!tvisfunc(fn) || !isluafunc(funcV(fn)) || g->hookmask != 0) return 0;
  return bc_op(proto_bc(funcproto(funcV(fn)))[1]) == BC_RET0;
}

/*
** Priority 4: Execute a batch of Event callbacks in a single FFM crossing.
** Copies fn_refs and PzVal args onto the C stack BEFORE the first lua_pcall so re-entrant
** Java upcalls reusing ThreadLocal scratch buffers can NEVER corrupt the batch!
** Returns:
**   0       = all callbacks completed with zero errors and zero mid-dispatch Add/Remove mutations
**   +(i+1)  = callback i errored (errcap + errObj left on Lua stack for Java reporting)
**   -(i+1)  = *gen_ptr != start_gen detected right after callback i (Java resumes remainder cleanly)
*/
LUA_API int32_t pz_trigger_batch(lua_State *L, const int32_t *fn_refs, int32_t count,
                                 const PzVal *args, int32_t nargs,
                                 const volatile int32_t *gen_ptr, int32_t start_gen)
{
  PzState *ps = pz_of(L);
  if (LJ_UNLIKELY(count <= 0 || count > PZ_MAX_BATCH || nargs < 0 || nargs > PZ_MAX_CALL_ARGS)) {
    return 0;
  }
  int32_t local_fns[PZ_MAX_BATCH];
  PzVal local_args[PZ_MAX_CALL_ARGS];
  memcpy(local_fns, fn_refs, (size_t)count * sizeof(int32_t));
  if (nargs > 0) memcpy(local_args, args, (size_t)nargs * sizeof(PzVal));

  ptrdiff_t saved_top = savestack(L, L->top);
  lj_state_checkstack(L, (MSize)(nargs + 3));
  int erridx = (int)(L->top - L->base) + 1;
  copyTV(L, L->top++, &ps->errcap);
  for (int32_t i = 0; i < count; i++) {
    int32_t fref = local_fns[i];
    if (LJ_UNLIKELY(fref <= 0 || fref > ps->refs_used)) {
      continue;
    }
    cTValue *ftv = &ps->refs[fref];
    if (pz_is_empty_lua(G(L), ftv)) continue;
    lj_state_checkstack(L, (MSize)(nargs + 2));
    copyTV(L, L->top++, ftv);
    for (int32_t j = 0; j < nargs; j++) {
      pz_push_val(L, ps, &local_args[j]);
    }
    int status = lua_pcall(L, nargs, 0, erridx);
    if (LJ_UNLIKELY(status != LUA_OK)) {
      return i + 1;
    }
    if (LJ_UNLIKELY(gen_ptr != NULL && *gen_ptr != start_gen)) {
      L->top = restorestack(L, saved_top);
      return -(i + 1);
    }
  }
  L->top = restorestack(L, saved_top);
  return 0;
}

/* Shared tail of the Priority 6 fused calls: pcall fn(self) if fn is a function. */
static int32_t pz_call_self(lua_State *L, PzState *ps, cTValue *fn, int32_t self_ref)
{
  if (!fn) return PZ_CALL_ABSENT;
  if (!tvisfunc(fn)) return PZ_FALLBACK;
  if (pz_is_empty_lua(G(L), fn)) return PZ_CALL_SKIPPED;
  PzVal self;
  self.tag = PZ_TAG_REF;
  self.data = (uint64_t)(uint32_t)self_ref;
  return pz_pcall_vals(L, ps, fn, &self, 1, 0) == LUA_OK ? PZ_CALL_OK : PZ_CALL_ERROR;
}

/*
** Priority 6 (LuaBackendClass): Fused rawget(typeTable, key) over metatable chain + void(self) call.
** Matches KahluaTableImpl.rawget semantics (walking direct metatables, NOT __index).
** Returns PZ_CALL_ABSENT / PZ_CALL_OK / PZ_CALL_SKIPPED / PZ_CALL_ERROR (errObj on stack) / PZ_FALLBACK.
*/
LUA_API int32_t pz_call_raw_method_void(lua_State *L, int32_t table_ref,
                                        int32_t key_ref, int32_t self_ref)
{
  PzState *ps = pz_of(L);
  GCtab *cur = pz_ref_tab(ps, table_ref);
  GCstr *ks = pz_ref_str(ps, key_ref);
  if (LJ_UNLIKELY(!cur || !ks || !pz_valid_ref(ps, self_ref)
                  || pz_px_is_handle(cur->pz_proxy))) {
    return PZ_FALLBACK;
  }
  int32_t foreign_px;
  cTValue *fn = pz_raw_chain_getstr(cur, ks, &foreign_px);
  if (foreign_px) return PZ_FALLBACK;
  return pz_call_self(L, ps, fn, self_ref);
}

/*
** Priority 6: Fused table-method lookup + void(self) call in 1 FFM crossing.
** Resolves table_ref[key_ref] over table __index chains without creating a LuaClosure proxy.
** Returns PZ_CALL_ABSENT (no-op) / PZ_CALL_OK / PZ_CALL_ERROR (errObj on stack) / PZ_FALLBACK
** (non-table __index, Foreign Table, or non-function value).
*/
LUA_API int32_t pz_call_method_void(lua_State *L, int32_t table_ref,
                                    int32_t key_ref, int32_t self_ref)
{
  PzState *ps = pz_of(L);
  GCtab *cur = pz_ref_tab(ps, table_ref);
  GCstr *ks = pz_ref_str(ps, key_ref);
  if (LJ_UNLIKELY(!cur || !ks || !pz_valid_ref(ps, self_ref))) {
    return PZ_FALLBACK;
  }
  int slow;
  cTValue *fn = pz_index_chain_getstr(G(L), cur, ks, &slow);
  if (slow) return PZ_FALLBACK;
  return pz_call_self(L, ps, fn, self_ref);
}

/* ---- Priority 7: Bulk Native TableWireCodec (ByteBuffer) --------------- */

#define PZ_WIRE_MAX_NESTING 256

static LJ_AINLINE void pz_put_u16(uint8_t *p, uint16_t v, int be)
{
  if (be) {
    p[0] = (uint8_t)(v >> 8);
    p[1] = (uint8_t)v;
  } else {
    p[0] = (uint8_t)v;
    p[1] = (uint8_t)(v >> 8);
  }
}

static LJ_AINLINE void pz_put_u32(uint8_t *p, uint32_t v, int be)
{
  if (be) {
    p[0] = (uint8_t)(v >> 24);
    p[1] = (uint8_t)(v >> 16);
    p[2] = (uint8_t)(v >> 8);
    p[3] = (uint8_t)v;
  } else {
    memcpy(p, &v, 4);
  }
}

static LJ_AINLINE void pz_put_u64(uint8_t *p, uint64_t v, int be)
{
  if (be) {
    p[0] = (uint8_t)(v >> 56);
    p[1] = (uint8_t)(v >> 48);
    p[2] = (uint8_t)(v >> 40);
    p[3] = (uint8_t)(v >> 32);
    p[4] = (uint8_t)(v >> 24);
    p[5] = (uint8_t)(v >> 16);
    p[6] = (uint8_t)(v >> 8);
    p[7] = (uint8_t)v;
  } else {
    memcpy(p, &v, 8);
  }
}

static LJ_AINLINE int16_t pz_get_i16(const uint8_t *p, int be)
{
  uint16_t v;
  if (be) {
    v = (uint16_t)(((uint16_t)p[0] << 8) | (uint16_t)p[1]);
  } else {
    memcpy(&v, p, 2);
  }
  return (int16_t)v;
}

static LJ_AINLINE int32_t pz_get_i32(const uint8_t *p, int be)
{
  uint32_t v;
  if (be) {
    v = ((uint32_t)p[0] << 24) | ((uint32_t)p[1] << 16) | ((uint32_t)p[2] << 8) | (uint32_t)p[3];
  } else {
    memcpy(&v, p, 4);
  }
  return (int32_t)v;
}

static LJ_AINLINE double pz_get_f64(const uint8_t *p, int be)
{
  uint64_t v;
  if (be) {
    v = ((uint64_t)p[0] << 56) | ((uint64_t)p[1] << 48) | ((uint64_t)p[2] << 40) | ((uint64_t)p[3] << 32)
      | ((uint64_t)p[4] << 24) | ((uint64_t)p[5] << 16) | ((uint64_t)p[6] << 8)  | (uint64_t)p[7];
  } else {
    memcpy(&v, p, 8);
  }
  double d;
  memcpy(&d, &v, 8);
  return d;
}

/* Returns PZ wire tag (0=str, 1=num, 2=tab, 3=bool), -1=skip, -2=foreign table fallback. */
static LJ_AINLINE int pz_wire_tag(cTValue *tv)
{
  if (tvisstr(tv)) return 0;
  if (tvisnum(tv)) return 1;
  if (tvisbool(tv)) return 3;
  if (tvistab(tv)) {
    return pz_px_is_handle(tabV(tv)->pz_proxy) ? -2 : 2;
  }
  return -1;
}

typedef struct PzWireWriter {
  uint8_t *dst;
  int32_t  pos;
  int32_t  cap;
  int      be;
} PzWireWriter;

static int pz_wire_save_tab(PzWireWriter *w, GCtab *t, int nesting);

static int pz_wire_write_val(PzWireWriter *w, int tag, cTValue *tv, int nesting)
{
  switch (tag) {
  case 0: {
    GCstr *s = strV(tv);
    MSize len = s->len;
    if ((int64_t)w->pos + 2 + (int64_t)len > (int64_t)w->cap) return PZ_WIRE_OVERFLOW;
    pz_put_u16(w->dst + w->pos, (uint16_t)len, w->be);
    w->pos += 2;
    if (len > 0) {
      memcpy(w->dst + w->pos, strdata(s), len);
      w->pos += (int32_t)len;
    }
    return 0;
  }
  case 1: {
    if (w->pos + 8 > w->cap) return PZ_WIRE_OVERFLOW;
    double d = numV(tv);
    if (d == 0.0) d = 0.0; /* normalize -0.0 to +0.0 matching Marshal.pop / BoxedStaticValues */
    uint64_t bits;
    memcpy(&bits, &d, 8);
    pz_put_u64(w->dst + w->pos, bits, w->be);
    w->pos += 8;
    return 0;
  }
  case 3:
    if (w->pos + 1 > w->cap) return PZ_WIRE_OVERFLOW;
    w->dst[w->pos++] = boolV(tv) ? (uint8_t)1 : (uint8_t)0;
    return 0;
  case 2:
    return pz_wire_save_tab(w, tabV(tv), nesting + 1);
  default:
    return PZ_WIRE_FALLBACK;
  }
}

static int pz_wire_save_tab(PzWireWriter *w, GCtab *t, int nesting)
{
  if (LJ_UNLIKELY(nesting >= PZ_WIRE_MAX_NESTING)) return PZ_WIRE_FALLBACK;
  if (LJ_UNLIKELY(pz_px_is_handle(t->pz_proxy))) return PZ_WIRE_FALLBACK;
  if (w->pos + 4 > w->cap) return PZ_WIRE_OVERFLOW;
  int32_t count_pos = w->pos;
  w->pos += 4;
  int32_t count = 0;

  /* 1. Array part in ascending index order (matching lua_next / TableWireCodec). */
  uint32_t asize = t->asize;
  if (asize > 0) {
    cTValue *arr = tvref(t->array);
    for (uint32_t i = 0; i < asize; i++) {
      cTValue *val = &arr[i];
      if (tvisnil(val)) continue;
      int vtag = pz_wire_tag(val);
      if (vtag == -2) return PZ_WIRE_FALLBACK;
      if (vtag < 0) continue;
      if (w->pos + 1 + 8 + 1 > w->cap) return PZ_WIRE_OVERFLOW;
      w->dst[w->pos++] = 1; /* number key */
      double kd = (double)i;
      uint64_t kbits;
      memcpy(&kbits, &kd, 8);
      pz_put_u64(w->dst + w->pos, kbits, w->be);
      w->pos += 8;
      w->dst[w->pos++] = (uint8_t)vtag;
      int rc = pz_wire_write_val(w, vtag, val, nesting);
      if (rc < 0) return rc;
      count++;
    }
  }

  /* 2. Hash part in D1 insertion order (tabord[0..tabcount-1]). */
  if (t->hmask > 0) {
    uint32_t hcount = tabcount(t);
    uint32_t *ord = tabord(t);
    Node *node = noderef(t->node);
    for (uint32_t i = 0; i < hcount; i++) {
      Node *n = &node[ord[i]];
      if (tvisnil(&n->val)) continue;
      int ktag = pz_wire_tag(&n->key);
      int vtag = pz_wire_tag(&n->val);
      if (ktag == -2 || vtag == -2) return PZ_WIRE_FALLBACK;
      if (ktag < 0 || vtag < 0) continue;
      if (w->pos + 1 > w->cap) return PZ_WIRE_OVERFLOW;
      w->dst[w->pos++] = (uint8_t)ktag;
      int rc = pz_wire_write_val(w, ktag, &n->key, nesting);
      if (rc < 0) return rc;
      if (w->pos + 1 > w->cap) return PZ_WIRE_OVERFLOW;
      w->dst[w->pos++] = (uint8_t)vtag;
      rc = pz_wire_write_val(w, vtag, &n->val, nesting);
      if (rc < 0) return rc;
      count++;
    }
  }

  pz_put_u32(w->dst + count_pos, (uint32_t)count, w->be);
  return 0;
}

LUA_API int32_t pz_table_save_bb(lua_State *L, int32_t table_ref,
                                 uint8_t *dst, int32_t cap, int32_t big_endian)
{
  PzState *ps = pz_of(L);
  if (LJ_UNLIKELY(table_ref <= 0 || table_ref > ps->refs_used || !tvistab(&ps->refs[table_ref]))) {
    return PZ_WIRE_FALLBACK;
  }
  PzWireWriter w;
  w.dst = dst;
  w.pos = 0;
  w.cap = cap;
  w.be = big_endian != 0;
  int rc = pz_wire_save_tab(&w, tabV(&ps->refs[table_ref]), 0);
  return rc < 0 ? rc : w.pos;
}

typedef struct PzWireReader {
  const uint8_t *src;
  int32_t        pos;
  int32_t        len;
  int            version;
  int            be;
} PzWireReader;

static int pz_wire_load_tab(lua_State *L, PzWireReader *r, GCtab *t, int nesting, int is_fresh);

static int pz_wire_read_str(lua_State *L, PzWireReader *r, TValue *out)
{
  if (r->pos + 2 > r->len) return PZ_WIRE_OVERFLOW;
  int16_t n = pz_get_i16(r->src + r->pos, r->be);
  r->pos += 2;
  if (n < 0) return PZ_WIRE_FALLBACK;
  if (r->pos + n > r->len) return PZ_WIRE_OVERFLOW;
  GCstr *s = lj_str_new(L, (const char *)(r->src + r->pos), (size_t)n);
  r->pos += n;
  setstrV(L, out, s);
  return 0;
}

static int pz_wire_read_val(lua_State *L, PzWireReader *r, uint8_t tag, TValue *out, int nesting)
{
  switch (tag) {
  case 0:
    return pz_wire_read_str(L, r, out);
  case 1: {
    if (r->pos + 8 > r->len) return PZ_WIRE_OVERFLOW;
    double d = pz_get_f64(r->src + r->pos, r->be);
    r->pos += 8;
    if (d == 0.0) d = 0.0;
    pz_setnum(out, d);
    return 0;
  }
  case 3:
    if (r->pos + 1 > r->len) return PZ_WIRE_OVERFLOW;
    setboolV(out, r->src[r->pos++] != 0);
    return 0;
  case 2: {
    if (nesting + 1 >= PZ_WIRE_MAX_NESTING) return PZ_WIRE_NESTING;
    if (r->pos + 4 > r->len) return PZ_WIRE_OVERFLOW;
    /* Peek child entry count so we pre-size the hash part once with zero rehashes! */
    int32_t child_count = pz_get_i32(r->src + r->pos, r->be);
    if (child_count < 0) return PZ_WIRE_FALLBACK;
    uint32_t hbits = child_count > 0 ? hsize2hbits((uint32_t)child_count) : 0;
    if (hbits > LJ_MAX_HBITS) hbits = LJ_MAX_HBITS;
    lj_state_checkstack(L, 4);
    GCtab *child = lj_tab_new(L, 0, hbits);
    ptrdiff_t child_off = savestack(L, L->top);
    settabV(L, L->top++, child); /* anchor child on Lua stack across recursive load */
    int rc = pz_wire_load_tab(L, r, child, nesting + 1, 1);
    child = tabV(restorestack(L, child_off));
    L->top = restorestack(L, child_off);
    if (rc < 0) return rc;
    settabV(L, out, child);
    return 0;
  }
  default:
    return PZ_WIRE_FALLBACK;
  }
}

static int pz_wire_load_tab(lua_State *L, PzWireReader *r, GCtab *t, int nesting, int is_fresh)
{
  if (r->pos + 4 > r->len) return PZ_WIRE_OVERFLOW;
  int32_t count = pz_get_i32(r->src + r->pos, r->be);
  r->pos += 4;
  if (count < 0) return PZ_WIRE_FALLBACK;
  if (!is_fresh) {
    if (t->asize > 0 || t->hmask > 0) {
      lj_tab_clear(t);
    }
    if (count > 0 && t->hmask + 1 < (uint32_t)count) {
      uint32_t hbits = hsize2hbits((uint32_t)count);
      if (hbits <= LJ_MAX_HBITS) {
        lj_tab_resize(L, t, t->asize, hbits);
      }
    }
  }
  t->nomm = 0;

  lj_state_checkstack(L, 4);
  ptrdiff_t base_off = savestack(L, L->top);
  for (int32_t i = 0; i < count; i++) {
    /* Fast path for version >= 25 string keys (99% of PZ modData/save tables):
    ** skips generic lj_tab_set dispatch and stack anchoring for primitive values. */
    if (LJ_LIKELY(r->version >= 25 && r->pos + 3 <= r->len && r->src[r->pos] == 0)) {
      int16_t klen = pz_get_i16(r->src + r->pos + 1, r->be);
      if (LJ_LIKELY(klen >= 0 && r->pos + 3 + klen + 1 <= r->len)) {
        const char *kptr = (const char *)(r->src + r->pos + 3);
        int32_t vpos = r->pos + 3 + klen;
        uint8_t vtag = r->src[vpos];
        if (vtag == 1 && vpos + 9 <= r->len) {
          GCstr *ks = lj_str_new(L, kptr, (size_t)klen);
          double d = pz_get_f64(r->src + vpos + 1, r->be);
          if (d == 0.0) d = 0.0;
          TValue *dst = lj_tab_setstr(L, t, ks);
          pz_setnum(dst, d);
          lj_gc_anybarriert(L, t);
          r->pos = vpos + 9;
          continue;
        }
        if (vtag == 3 && vpos + 2 <= r->len) {
          GCstr *ks = lj_str_new(L, kptr, (size_t)klen);
          TValue *dst = lj_tab_setstr(L, t, ks);
          setboolV(dst, r->src[vpos + 1] != 0);
          lj_gc_anybarriert(L, t);
          r->pos = vpos + 2;
          continue;
        }
        if (vtag == 0 && vpos + 3 <= r->len) {
          int16_t vlen = pz_get_i16(r->src + vpos + 1, r->be);
          if (LJ_LIKELY(vlen >= 0 && vpos + 3 + vlen <= r->len)) {
            GCstr *ks = lj_str_new(L, kptr, (size_t)klen);
            TValue *base = restorestack(L, base_off);
            setstrV(L, base, ks);
            L->top = base + 1;
            GCstr *vs = lj_str_new(L, (const char *)(r->src + vpos + 3), (size_t)vlen);
            TValue *dst = lj_tab_setstr(L, t, ks);
            setstrV(L, dst, vs);
            lj_gc_anybarriert(L, t);
            L->top = restorestack(L, base_off);
            r->pos = vpos + 3 + vlen;
            continue;
          }
        }
        if (vtag == 2 && vpos + 5 <= r->len) {
          if (nesting + 1 >= PZ_WIRE_MAX_NESTING) return PZ_WIRE_NESTING;
          int32_t child_count = pz_get_i32(r->src + vpos + 1, r->be);
          if (LJ_LIKELY(child_count >= 0)) {
            uint32_t hbits = child_count > 0 ? hsize2hbits((uint32_t)child_count) : 0;
            if (hbits > LJ_MAX_HBITS) hbits = LJ_MAX_HBITS;
            lj_state_checkstack(L, 4);
            GCstr *ks = lj_str_new(L, kptr, (size_t)klen);
            TValue *base = restorestack(L, base_off);
            setstrV(L, base, ks);
            L->top = base + 1;
            GCtab *child = lj_tab_new(L, 0, hbits);
            base = restorestack(L, base_off);
            settabV(L, base + 1, child);
            L->top = base + 2;
            r->pos = vpos + 1;
            int rc = pz_wire_load_tab(L, r, child, nesting + 1, 1);
            if (rc < 0) { L->top = restorestack(L, base_off); return rc; }
            base = restorestack(L, base_off);
            ks = strV(base);
            child = tabV(base + 1);
            TValue *dst = lj_tab_setstr(L, t, ks);
            settabV(L, dst, child);
            lj_gc_anybarriert(L, t);
            L->top = restorestack(L, base_off);
            continue;
          }
        }
      }
    }

    lj_state_checkstack(L, 4);
    TValue *base = restorestack(L, base_off);
    setnilV(base);
    setnilV(base + 1);
    L->top = base + 2;
    TValue kv, vv;
    setnilV(&kv);
    setnilV(&vv);
    int rc;
    if (r->version >= 25) {
      if (r->pos + 1 > r->len) { L->top = restorestack(L, base_off); return PZ_WIRE_OVERFLOW; }
      uint8_t ktag = r->src[r->pos++];
      rc = pz_wire_read_val(L, r, ktag, &kv, nesting);
      if (rc < 0) { L->top = restorestack(L, base_off); return rc; }
      copyTV(L, restorestack(L, base_off), &kv);
      if (r->pos + 1 > r->len) { L->top = restorestack(L, base_off); return PZ_WIRE_OVERFLOW; }
      uint8_t vtag = r->src[r->pos++];
      rc = pz_wire_read_val(L, r, vtag, &vv, nesting);
      if (rc < 0) { L->top = restorestack(L, base_off); return rc; }
      copyTV(L, restorestack(L, base_off) + 1, &vv);
    } else {
      if (r->pos + 1 > r->len) { L->top = restorestack(L, base_off); return PZ_WIRE_OVERFLOW; }
      uint8_t vtag = r->src[r->pos++];
      rc = pz_wire_read_str(L, r, &kv);
      if (rc < 0) { L->top = restorestack(L, base_off); return rc; }
      copyTV(L, restorestack(L, base_off), &kv);
      rc = pz_wire_read_val(L, r, vtag, &vv, nesting);
      if (rc < 0) { L->top = restorestack(L, base_off); return rc; }
      copyTV(L, restorestack(L, base_off) + 1, &vv);
    }
    TValue *kslot = restorestack(L, base_off);
    TValue *vslot = kslot + 1;
    if (tvisnil(kslot) || (tvisnum(kslot) && tvisnan(kslot))) {
      L->top = kslot;
      return PZ_WIRE_FALLBACK;
    }
    TValue *dst = lj_tab_set(L, t, kslot);
    copyTV(L, dst, vslot);
    lj_gc_anybarriert(L, t);
    L->top = restorestack(L, base_off);
  }
  return 0;
}

LUA_API int32_t pz_table_load_bb(lua_State *L, int32_t table_ref,
                                 const uint8_t *src, int32_t len,
                                 int32_t version, int32_t nesting, int32_t big_endian)
{
  PzState *ps = pz_of(L);
  if (LJ_UNLIKELY(table_ref <= 0 || table_ref > ps->refs_used || !tvistab(&ps->refs[table_ref]))) {
    return PZ_WIRE_FALLBACK;
  }
  GCtab *t = tabV(&ps->refs[table_ref]);
  if (LJ_UNLIKELY(pz_px_is_handle(t->pz_proxy))) return PZ_WIRE_FALLBACK;
  lj_gc_check(L);
  ptrdiff_t saved_top = savestack(L, L->top);
  PzWireReader r;
  r.src = src;
  r.pos = 0;
  r.len = len;
  r.version = version;
  r.be = big_endian != 0;
  int rc = pz_wire_load_tab(L, &r, t, nesting, 0);
  L->top = restorestack(L, saved_top);
  return rc < 0 ? rc : r.pos;
}

/* ---- Priority 7: Zero-Lua-Alloc C Frame Introspection ------------------ */

LUA_API void pz_register_internal_cfn(lua_State *L, int32_t idx)
{
  PzState *ps = pz_of(L);
  cTValue *tv = pz_idx2adr(L, idx);
  if (tvisfunc(tv) && ps->internal_cfn_count < 16) {
    ps->internal_cfns[ps->internal_cfn_count++] = funcV(tv);
  }
}

static LJ_AINLINE int pz_is_internal_cfn(PzState *ps, GCfunc *fn)
{
  if (iscfunc(fn) && fn->c.f == pz_l_jfid) return 1;
  for (int32_t i = 0; i < ps->internal_cfn_count; i++) {
    if (ps->internal_cfns[i] == fn) return 1;
  }
  return 0;
}

static LJ_AINLINE lua_State *pz_resolve_thread(lua_State *L, PzState *ps, int32_t co_ref)
{
  if (co_ref <= 0) return L;
  if (co_ref <= ps->refs_used && tvisthread(&ps->refs[co_ref])) {
    return threadV(&ps->refs[co_ref]);
  }
  return NULL;
}

/* Counts visible Lua/Java/C frames on L (co_ref == 0) or coroutine co_ref (> 0). */
LUA_API int32_t pz_frame_count(lua_State *L, int32_t co_ref)
{
  PzState *ps = pz_of(L);
  lua_State *target = pz_resolve_thread(L, ps, co_ref);
  if (!target) return 0;
  lua_Debug ar;
  int level = 0;
  int32_t count = 0;
  while (lua_getstack(target, level, &ar)) {
    if (lua_getinfo(target, "Sf", &ar)) {
      GCfunc *fn = funcV(--target->top);
      if (iscfunc(fn) && fn->c.f == pz_c_dispatch && pz_px_is_handle(fn->c.pz_proxy)) {
        count++;
      } else if (ar.what[0] == 'C') {
        if (!pz_is_internal_cfn(ps, fn)) count++;
      } else if (strstr(ar.short_src, "bridge.lua") == NULL) {
        count++;
      }
    }
    level++;
  }
  return count;
}

/*
** Captures visible frames (innermost first, index 0) into caller's PzFrameInfo[max_frames] buffer.
** Returns total visible frames (may exceed max_frames if truncated).
*/
LUA_API int32_t pz_snapshot_frames(lua_State *L, int32_t co_ref,
                                   PzFrameInfo *out, int32_t max_frames)
{
  PzState *ps = pz_of(L);
  lua_State *target = pz_resolve_thread(L, ps, co_ref);
  if (!target) return 0;
  lua_Debug ar;
  int level = 0;
  int32_t n = 0;
  while (lua_getstack(target, level, &ar)) {
    if (lua_getinfo(target, "Snlf", &ar)) {
      GCfunc *fn = funcV(--target->top);
      if (iscfunc(fn) && fn->c.f == pz_c_dispatch && pz_px_is_handle(fn->c.pz_proxy)) {
        if (n < max_frames) {
          out[n].kind = PZ_FRAME_JAVA;
          out[n].line = pz_px_handle_id(fn->c.pz_proxy);
          out[n].src_len = 0;
          out[n].name_len = 0;
          out[n].src_ptr = 0;
          out[n].name_ptr = 0;
        }
        n++;
      } else if (ar.what[0] == 'C') {
        if (!pz_is_internal_cfn(ps, fn)) {
          if (n < max_frames) {
            out[n].kind = PZ_FRAME_C;
            out[n].line = 0;
            out[n].src_len = 0;
            out[n].src_ptr = 0;
            if (ar.name) {
              out[n].name_len = (int32_t)strlen(ar.name);
              out[n].name_ptr = (uint64_t)(uintptr_t)ar.name;
            } else {
              out[n].name_len = 0;
              out[n].name_ptr = 0;
            }
          }
          n++;
        }
      } else if (strstr(ar.short_src, "bridge.lua") == NULL) {
        if (n < max_frames) {
          out[n].kind = PZ_FRAME_LUA;
          out[n].line = ar.currentline;
          if (ar.source) {
            out[n].src_len = (int32_t)strlen(ar.source);
            out[n].src_ptr = (uint64_t)(uintptr_t)ar.source;
          } else {
            out[n].src_len = 0;
            out[n].src_ptr = 0;
          }
          if (ar.name) {
            out[n].name_len = (int32_t)strlen(ar.name);
            out[n].name_ptr = (uint64_t)(uintptr_t)ar.name;
          } else {
            out[n].name_len = 0;
            out[n].name_ptr = 0;
          }
        }
        n++;
      }
    }
    level++;
  }
  return n;
}
