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
    GCtab *t = tabV(tv);
    int32_t px = t->pz_proxy;
    if (px > 0) {
      out->tag = PZ_TAG_TABLE_PROXY;
      out->aux = 0;
      out->data = (uint64_t)(uint32_t)(px - 1);
    } else if (px < 0) {
      out->tag = PZ_TAG_FOREIGN_TAB;
      out->aux = 0;
      out->data = (uint64_t)(uint32_t)(~px);
    } else {
      out->tag = PZ_TAG_TABLE_NEW;
      out->aux = 0;
      out->data = 0;
    }
  } else if (tvisfunc(tv)) {
    GCfunc *fn = funcV(tv);
    int32_t px = fn->c.pz_proxy;
    if (px < 0) {
      out->tag = PZ_TAG_FUNC_JAVA;
      out->aux = 0;
      out->data = (uint64_t)(uint32_t)(~px);
    } else if (px > 0) {
      out->tag = PZ_TAG_FUNC_PROXY;
      out->aux = 0;
      out->data = (uint64_t)(uint32_t)(px - 1);
    } else {
      out->tag = PZ_TAG_FUNC_NEW;
      out->aux = 0;
      out->data = 0;
    }
  } else if (tvisthread(tv)) {
    lua_State *th = threadV(tv);
    int32_t px = th->pz_proxy;
    if (px > 0) {
      out->tag = PZ_TAG_THREAD_PROXY;
      out->aux = 0;
      out->data = (uint64_t)(uint32_t)(px - 1);
    } else {
      out->tag = PZ_TAG_THREAD_NEW;
      out->aux = 0;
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
    int32_t id = (int32_t)v->data;
    if (LJ_LIKELY(id >= 0 && id < ps->udata_cap && ps->udata_by_id[id] != NULL)) {
      setudataV(L, L->top++, ps->udata_by_id[id]);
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

  int32_t umax = ps->udata_max_id;
  GCudata **uarr = ps->udata_by_id;
  for (int32_t i = 0; i <= umax; i++) {
    GCudata *ud = uarr[i];
    if (ud && (iswhite(obj2gco(ud)) || (ud->marked & LJ_GC_FINALIZED))) {
      uarr[i] = NULL;
    }
  }

  int32_t cmax = ps->cfunc_max_id;
  GCfunc **carr = ps->cfunc_by_id;
  for (int32_t i = 0; i <= cmax; i++) {
    GCfunc *fn = carr[i];
    if (fn && iswhite(obj2gco(fn))) {
      carr[i] = NULL;
    }
  }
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
  if (LJ_LIKELY(fn->c.pz_proxy >= 0)) return;
  PzState *ps = (PzState *)g->pz_state;
  if (!ps) return;
  int32_t id = ~fn->c.pz_proxy;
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
  int32_t handle_id = ~fn->c.pz_proxy;
  int32_t nargs = (int32_t)(L->top - L->base);
  PzCallFrame *cf = NULL;

  if (LJ_LIKELY(ps->depth < PZ_MAX_CALL_DEPTH)) {
    cf = &ps->frames[ps->depth++];
    cf->nargs = nargs;
    cf->ret_count = 0;
    cf->ret_aux = 0;
    int32_t npack = nargs < PZ_MAX_INLINE_ARGS ? nargs : PZ_MAX_INLINE_ARGS;
    cTValue *base = L->base;
    for (int32_t i = 0; i < npack; i++) {
      pz_pack_tv(base + i, &cf->args[i]);
    }
  }

  int32_t status = ps->dispatch_fn(L, handle_id, nargs, cf);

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

/* Helper exposed to bridge.lua snapshot(): returns javaFunc handleId for pz_c_dispatch closures. */
static int pz_l_jfid(lua_State *L)
{
  if (L->base < L->top && tvisfunc(L->base)) {
    GCfunc *fn = funcV(L->base);
    if (iscfunc(fn) && fn->c.f == pz_c_dispatch && fn->c.pz_proxy < 0) {
      setnumV(L->top++, (lua_Number)(~fn->c.pz_proxy));
      return 1;
    }
  }
  setnilV(L->top++);
  return 1;
}

/* ---- Exported LUA_API surface ------------------------------------------ */

LUA_API void *pz_init(lua_State *L, PzDispatchFn dispatch_fn)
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
  return ps;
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
  int32_t want = expected_proxy_id + 1;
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
    tabV(tv)->pz_proxy = ~foreign_handle_id;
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

  if (!overwrite_dead && *pxp > 0) {
    return -(*pxp);
  }
  int32_t ref = pz_ref_alloc(ps, tv);
  if (ref > 0) {
    *pxp = new_proxy_id + 1;
  }
  return ref;
}

/* Creates a new empty Lua table, marks it with new_proxy_id, stores in ps->refs, returns ref. */
LUA_API int32_t pz_new_table_proxy(lua_State *L, int32_t new_proxy_id)
{
  PzState *ps = pz_of(L);
  lj_gc_check(L);
  GCtab *t = lj_tab_new(L, 0, 0);
  t->pz_proxy = new_proxy_id + 1;
  TValue tv;
  settabV(L, &tv, t);
  return pz_ref_alloc(ps, &tv);
}

/* ---- JavaFunction & Userdata C Caches ---------------------------------- */

LUA_API void pz_push_javafunc(lua_State *L, int32_t handle_id)
{
  PzState *ps = pz_of(L);
  lj_state_checkstack(L, 1);
  if (LJ_LIKELY(handle_id >= 0 && handle_id < ps->cfunc_cap && ps->cfunc_by_id[handle_id] != NULL)) {
    setfuncV(L, L->top++, ps->cfunc_by_id[handle_id]);
    return;
  }
  lj_gc_check(L);
  GCfunc *fn = lj_func_newC(L, 0, tabref(L->env));
  fn->c.f = pz_c_dispatch;
  fn->c.pz_proxy = ~handle_id;
  if (handle_id >= 0) {
    pz_ensure_cfunc_cap(ps, handle_id);
    if (handle_id < ps->cfunc_cap) {
      ps->cfunc_by_id[handle_id] = fn;
      if (handle_id > ps->cfunc_max_id) ps->cfunc_max_id = handle_id;
    }
  }
  setfuncV(L, L->top++, fn);
}

/* Critical-safe: returns 1 if handle_id has a live cached GCudata in ps->udata_by_id. */
LUA_API int32_t pz_udata_is_cached(lua_State *L, int32_t handle_id)
{
  PzState *ps = pz_of(L);
  return (handle_id >= 0 && handle_id < ps->udata_cap && ps->udata_by_id[handle_id] != NULL) ? 1 : 0;
}

LUA_API int32_t pz_push_cached_userdata(lua_State *L, int32_t handle_id)
{
  PzState *ps = pz_of(L);
  if (LJ_LIKELY(handle_id >= 0 && handle_id < ps->udata_cap && ps->udata_by_id[handle_id] != NULL)) {
    lj_state_checkstack(L, 1);
    setudataV(L, L->top++, ps->udata_by_id[handle_id]);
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

/* ---- Priority 3: Critical-Safe Table Read Helpers ---------------------- */

/* Critical-safe: rawget(table, key) without metatable walk (for TableDelegate.get). */
LUA_API int32_t pz_rawget_str_direct(lua_State *L, int32_t table_ref,
                                     const char *key, int32_t key_len, PzVal *out)
{
  PzState *ps = pz_of(L);
  if (LJ_UNLIKELY(table_ref <= 0 || table_ref > ps->refs_used || !tvistab(&ps->refs[table_ref]))) {
    out->tag = PZ_TAG_NIL;
    return 0;
  }
  GCstr *ks = lj_str_find_interned(G(L), key, (size_t)key_len);
  if (!ks) {
    out->tag = PZ_TAG_NIL;
    return 0;
  }
  cTValue *v = lj_tab_getstr(tabV(&ps->refs[table_ref]), ks);
  if (v && !tvisnil(v)) {
    pz_pack_tv(v, out);
  } else {
    out->tag = PZ_TAG_NIL;
  }
  return 0;
}

/*
** Critical-safe: KahluaTableImpl.rawget(String) with metatable-chain fallback.
** Returns 0 when *out holds the value (or *_NEW), or 1 when a Foreign Table metatable
** was encountered (out->tag = PZ_TAG_FOREIGN_TAB, out->data = foreignHandleId).
*/
LUA_API int32_t pz_rawget_str_mt(lua_State *L, int32_t table_ref,
                                 const char *key, int32_t key_len, PzVal *out)
{
  PzState *ps = pz_of(L);
  if (LJ_UNLIKELY(table_ref <= 0 || table_ref > ps->refs_used || !tvistab(&ps->refs[table_ref]))) {
    out->tag = PZ_TAG_NIL;
    return 0;
  }
  GCtab *cur = tabV(&ps->refs[table_ref]);
  GCstr *ks = lj_str_find_interned(G(L), key, (size_t)key_len);
  if (LJ_UNLIKELY(!ks)) {
    /* Key is not interned in Lua, so only a Foreign Table metatable could possibly hold it. */
    GCtab *mt = tabref(cur->metatable);
    for (int hops = 0; mt && hops < PZ_MAX_METATABLE_HOPS; hops++, mt = tabref(mt->metatable)) {
      if (LJ_UNLIKELY(mt->pz_proxy < 0)) {
        out->tag = PZ_TAG_FOREIGN_TAB;
        out->aux = 0;
        out->data = (uint64_t)(uint32_t)(~mt->pz_proxy);
        return 1;
      }
    }
    out->tag = PZ_TAG_NIL;
    return 0;
  }

  cTValue *v = lj_tab_getstr(cur, ks);
  if (v && !tvisnil(v)) {
    pz_pack_tv(v, out);
    return 0;
  }
  GCtab *mt = tabref(cur->metatable);
  for (int hops = 0; mt && hops < PZ_MAX_METATABLE_HOPS; hops++, mt = tabref(mt->metatable)) {
    if (LJ_UNLIKELY(mt->pz_proxy < 0)) {
      out->tag = PZ_TAG_FOREIGN_TAB;
      out->aux = 0;
      out->data = (uint64_t)(uint32_t)(~mt->pz_proxy);
      return 1;
    }
    v = lj_tab_getstr(mt, ks);
    if (v && !tvisnil(v)) {
      pz_pack_tv(v, out);
      return 0;
    }
  }
  out->tag = PZ_TAG_NIL;
  return 0;
}

/* Critical-safe: KahluaTableImpl.rawget(int) with metatable-chain fallback. */
LUA_API int32_t pz_rawget_int_mt(lua_State *L, int32_t table_ref, int32_t key, PzVal *out)
{
  PzState *ps = pz_of(L);
  if (LJ_UNLIKELY(table_ref <= 0 || table_ref > ps->refs_used || !tvistab(&ps->refs[table_ref]))) {
    out->tag = PZ_TAG_NIL;
    return 0;
  }
  GCtab *cur = tabV(&ps->refs[table_ref]);
  cTValue *v = lj_tab_getint(cur, key);
  if (v && !tvisnil(v)) {
    pz_pack_tv(v, out);
    return 0;
  }
  GCtab *mt = tabref(cur->metatable);
  for (int hops = 0; mt && hops < PZ_MAX_METATABLE_HOPS; hops++, mt = tabref(mt->metatable)) {
    if (LJ_UNLIKELY(mt->pz_proxy < 0)) {
      out->tag = PZ_TAG_FOREIGN_TAB;
      out->aux = 0;
      out->data = (uint64_t)(uint32_t)(~mt->pz_proxy);
      return 1;
    }
    v = lj_tab_getint(mt, key);
    if (v && !tvisnil(v)) {
      pz_pack_tv(v, out);
      return 0;
    }
  }
  out->tag = PZ_TAG_NIL;
  return 0;
}

/*
** Critical-safe: Lua t[key] lookup (for KahluaThread.tableget / UIManager.tableget).
** Walks table-valued __index chains (honouring D16 metatable-chain inheritance).
** Sets out->tag = PZ_TAG_SLOW only if __index is a function or a Foreign Table is hit.
*/
LUA_API int32_t pz_table_get_str(lua_State *L, int32_t table_ref,
                                 const char *key, int32_t key_len, PzVal *out)
{
  PzState *ps = pz_of(L);
  global_State *g = G(L);
  if (LJ_UNLIKELY(table_ref <= 0 || table_ref > ps->refs_used || !tvistab(&ps->refs[table_ref]))) {
    out->tag = PZ_TAG_SLOW;
    return 0;
  }
  GCstr *ks = lj_str_find_interned(g, key, (size_t)key_len);
  GCstr *idx_name = mmname_str(g, MM_index);
  GCtab *cur = tabV(&ps->refs[table_ref]);

  for (int hops = 0; hops < PZ_MAX_METATABLE_HOPS; hops++) {
    if (LJ_UNLIKELY(cur->pz_proxy < 0)) {
      out->tag = PZ_TAG_SLOW;
      return 0;
    }
    if (ks) {
      cTValue *v = lj_tab_getstr(cur, ks);
      if (v && !tvisnil(v)) {
        pz_pack_tv(v, out);
        return 0;
      }
    }
    GCtab *mt = tabref(cur->metatable);
    if (!mt) {
      out->tag = PZ_TAG_NIL;
      return 0;
    }
    if (mt->nomm & (1u << MM_index)) {
      out->tag = PZ_TAG_NIL;
      return 0;
    }
    cTValue *mo = lj_meta_chain_getstr(mt, idx_name, MM_index);
    if (!mo || tvisnil(mo)) {
      out->tag = PZ_TAG_NIL;
      return 0;
    }
    if (!tvistab(mo)) {
      out->tag = PZ_TAG_SLOW;
      return 0;
    }
    cur = tabV(mo);
  }
  out->tag = PZ_TAG_SLOW;
  return 0;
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
  GCtab *t = tabV(&ps->refs[table_ref]);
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
  GCtab *t = tabV(&ps->refs[table_ref]);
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
  GCtab *t = tabV(&ps->refs[table_ref]);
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
  GCtab *t = tabV(&ps->refs[table_ref]);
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
  GCtab *t = tabV(&ps->refs[table_ref]);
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
  GCtab *t = tabV(&ps->refs[table_ref]);
  GCfunc *fn = NULL;
  if (LJ_LIKELY(handle_id >= 0 && handle_id < ps->cfunc_cap)) {
    fn = ps->cfunc_by_id[handle_id];
  }
  if (!fn) {
    lj_gc_check(L);
    fn = lj_func_newC(L, 0, tabref(L->env));
    fn->c.f = pz_c_dispatch;
    fn->c.pz_proxy = ~handle_id;
    if (handle_id >= 0) {
      pz_ensure_cfunc_cap(ps, handle_id);
      if (handle_id < ps->cfunc_cap) {
        ps->cfunc_by_id[handle_id] = fn;
        if (handle_id > ps->cfunc_max_id) ps->cfunc_max_id = handle_id;
      }
    }
  }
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

/* Critical-safe: rawget(table, pinnedStrRef) with metatable-chain fallback. */
LUA_API int32_t pz_rawget_strref_mt(lua_State *L, int32_t table_ref, int32_t key_ref, PzVal *out)
{
  PzState *ps = pz_of(L);
  if (LJ_UNLIKELY(table_ref <= 0 || table_ref > ps->refs_used || !tvistab(&ps->refs[table_ref]) ||
                  key_ref <= 0 || key_ref > ps->refs_used || !tvisstr(&ps->refs[key_ref]))) {
    out->tag = PZ_TAG_NIL;
    return 0;
  }
  GCtab *cur = tabV(&ps->refs[table_ref]);
  GCstr *ks = strV(&ps->refs[key_ref]);
  cTValue *v = lj_tab_getstr(cur, ks);
  if (v && !tvisnil(v)) {
    pz_pack_tv(v, out);
    return 0;
  }
  GCtab *mt = tabref(cur->metatable);
  for (int hops = 0; mt && hops < PZ_MAX_METATABLE_HOPS; hops++, mt = tabref(mt->metatable)) {
    if (LJ_UNLIKELY(mt->pz_proxy < 0)) {
      out->tag = PZ_TAG_FOREIGN_TAB;
      out->aux = 0;
      out->data = (uint64_t)(uint32_t)(~mt->pz_proxy);
      return 1;
    }
    v = lj_tab_getstr(mt, ks);
    if (v && !tvisnil(v)) {
      pz_pack_tv(v, out);
      return 0;
    }
  }
  out->tag = PZ_TAG_NIL;
  return 0;
}

/* Critical-safe: Lua t[pinnedStrRef] table __index chain walk (for UIManager.tableget). */
LUA_API int32_t pz_table_get_strref(lua_State *L, int32_t table_ref, int32_t key_ref, PzVal *out)
{
  PzState *ps = pz_of(L);
  global_State *g = G(L);
  if (LJ_UNLIKELY(table_ref <= 0 || table_ref > ps->refs_used || !tvistab(&ps->refs[table_ref]) ||
                  key_ref <= 0 || key_ref > ps->refs_used || !tvisstr(&ps->refs[key_ref]))) {
    out->tag = PZ_TAG_SLOW;
    return 0;
  }
  GCstr *ks = strV(&ps->refs[key_ref]);
  GCstr *idx_name = mmname_str(g, MM_index);
  GCtab *cur = tabV(&ps->refs[table_ref]);
  for (int hops = 0; hops < PZ_MAX_METATABLE_HOPS; hops++) {
    if (LJ_UNLIKELY(cur->pz_proxy < 0)) {
      out->tag = PZ_TAG_SLOW;
      return 0;
    }
    cTValue *v = lj_tab_getstr(cur, ks);
    if (v && !tvisnil(v)) {
      pz_pack_tv(v, out);
      return 0;
    }
    GCtab *mt = tabref(cur->metatable);
    if (!mt || (mt->nomm & (1u << MM_index))) {
      out->tag = PZ_TAG_NIL;
      return 0;
    }
    cTValue *mo = lj_meta_chain_getstr(mt, idx_name, MM_index);
    if (!mo || tvisnil(mo)) {
      out->tag = PZ_TAG_NIL;
      return 0;
    }
    if (!tvistab(mo)) {
      out->tag = PZ_TAG_SLOW;
      return 0;
    }
    cur = tabV(mo);
  }
  out->tag = PZ_TAG_SLOW;
  return 0;
}

LUA_API void pz_rawset_int_num(lua_State *L, int32_t table_ref, int32_t key, double val)
{
  PzState *ps = pz_of(L);
  GCtab *t = tabV(&ps->refs[table_ref]);
  TValue *slot = lj_tab_setint(L, t, key);
  pz_setnum(slot, val);
  lj_gc_anybarriert(L, t);
}

LUA_API void pz_rawset_int_nil(lua_State *L, int32_t table_ref, int32_t key)
{
  PzState *ps = pz_of(L);
  GCtab *t = tabV(&ps->refs[table_ref]);
  TValue *slot = (TValue *)lj_tab_getint(t, key);
  if (slot && !tvisnil(slot)) {
    setnilV(slot);
  }
}

/* ---- Fused Java -> Lua pcallVoid (foundation for Priority 4) ----------- */

LUA_API int32_t pz_pcall_void_0(lua_State *L, int32_t fn_ref)
{
  PzState *ps = pz_of(L);
  ptrdiff_t saved_top = savestack(L, L->top);
  lj_state_checkstack(L, 3);
  int erridx = (int)(L->top - L->base) + 1;
  copyTV(L, L->top++, &ps->errcap);
  copyTV(L, L->top++, &ps->refs[fn_ref]);
  int status = lua_pcall(L, 0, 0, erridx);
  if (LJ_LIKELY(status == LUA_OK)) {
    L->top = restorestack(L, saved_top);
    return 0;
  }
  return status;
}

LUA_API int32_t pz_pcall_void_1_ref(lua_State *L, int32_t fn_ref, int32_t arg0_ref)
{
  PzState *ps = pz_of(L);
  ptrdiff_t saved_top = savestack(L, L->top);
  lj_state_checkstack(L, 4);
  int erridx = (int)(L->top - L->base) + 1;
  copyTV(L, L->top++, &ps->errcap);
  copyTV(L, L->top++, &ps->refs[fn_ref]);
  copyTV(L, L->top++, &ps->refs[arg0_ref]);
  int status = lua_pcall(L, 1, 0, erridx);
  if (LJ_LIKELY(status == LUA_OK)) {
    L->top = restorestack(L, saved_top);
    return 0;
  }
  return status;
}

/*
** Priority 4: Execute a batch of Event callbacks in a single FFM crossing.
** Returns 0 when all callbacks succeeded, or (i + 1) if callback i errored
** (leaving errcap + error object on the Lua stack for Java error reporting).
*/
LUA_API int32_t pz_trigger_batch(lua_State *L, const int32_t *fn_refs, int32_t count,
                                 const int32_t *arg_refs, int32_t nargs)
{
  PzState *ps = pz_of(L);
  ptrdiff_t saved_top = savestack(L, L->top);
  lj_state_checkstack(L, (MSize)(nargs + 3));
  int erridx = (int)(L->top - L->base) + 1;
  copyTV(L, L->top++, &ps->errcap);
  for (int32_t i = 0; i < count; i++) {
    int32_t fref = fn_refs[i];
    if (LJ_UNLIKELY(fref <= 0 || fref > ps->refs_used)) {
      continue;
    }
    copyTV(L, L->top++, &ps->refs[fref]);
    for (int32_t j = 0; j < nargs; j++) {
      int32_t aref = arg_refs[j];
      if (LJ_LIKELY(aref > 0 && aref <= ps->refs_used)) {
        copyTV(L, L->top++, &ps->refs[aref]);
      } else {
        setnilV(L->top++);
      }
    }
    int status = lua_pcall(L, nargs, 0, erridx);
    if (LJ_UNLIKELY(status != LUA_OK)) {
      return i + 1;
    }
  }
  L->top = restorestack(L, saved_top);
  return 0;
}

/*
** Priority 6: Fused table-method lookup + void(self) call in 1 FFM crossing.
** Resolves table_ref[key_ref] over table __index chains without creating a LuaClosure proxy.
** Returns: 0 = method absent (no-op), 1 = called & succeeded, 2 = Lua error (obj on stack),
**         -1 = fallback (non-table __index, foreign table, or non-function value).
*/
LUA_API int32_t pz_call_method_void(lua_State *L, int32_t table_ref,
                                    int32_t key_ref, int32_t self_ref)
{
  PzState *ps = pz_of(L);
  global_State *g = G(L);
  if (LJ_UNLIKELY(table_ref <= 0 || table_ref > ps->refs_used || !tvistab(&ps->refs[table_ref]) ||
                  key_ref <= 0 || key_ref > ps->refs_used || !tvisstr(&ps->refs[key_ref]) ||
                  self_ref <= 0 || self_ref > ps->refs_used)) {
    return -1;
  }
  GCstr *ks = strV(&ps->refs[key_ref]);
  GCstr *idx_name = mmname_str(g, MM_index);
  GCtab *cur = tabV(&ps->refs[table_ref]);
  cTValue *fn = NULL;

  for (int hops = 0; hops < PZ_MAX_METATABLE_HOPS; hops++) {
    if (LJ_UNLIKELY(cur->pz_proxy < 0)) {
      return -1;
    }
    cTValue *v = lj_tab_getstr(cur, ks);
    if (v && !tvisnil(v)) {
      fn = v;
      break;
    }
    GCtab *mt = tabref(cur->metatable);
    if (!mt || (mt->nomm & (1u << MM_index))) {
      return 0;
    }
    cTValue *mo = lj_meta_chain_getstr(mt, idx_name, MM_index);
    if (!mo || tvisnil(mo)) {
      return 0;
    }
    if (!tvistab(mo)) {
      return -1;
    }
    cur = tabV(mo);
  }
  if (!fn || !tvisfunc(fn)) {
    return -1;
  }

  ptrdiff_t saved_top = savestack(L, L->top);
  lj_state_checkstack(L, 4);
  int erridx = (int)(L->top - L->base) + 1;
  copyTV(L, L->top++, &ps->errcap);
  copyTV(L, L->top++, fn);
  copyTV(L, L->top++, &ps->refs[self_ref]);
  int status = lua_pcall(L, 1, 0, erridx);
  if (LJ_LIKELY(status == LUA_OK)) {
    L->top = restorestack(L, saved_top);
    return 1;
  }
  return 2;
}
