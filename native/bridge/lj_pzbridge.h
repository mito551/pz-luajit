/*
** pz-luajit native bridge seam (Priorities 1 & 3, extensible for 2, 4-7).
** Compiled directly into libluajit.so / lua51.dll via scripts/build-luajit.sh.
*/
#ifndef _LJ_PZBRIDGE_H
#define _LJ_PZBRIDGE_H

#include "lj_obj.h"

/* Value tags shared across the C <-> Panama FFM boundary. */
#define PZ_TAG_NIL          0
#define PZ_TAG_BOOL         1
#define PZ_TAG_NUM          2
#define PZ_TAG_STR          3
#define PZ_TAG_USERDATA     4   /* data = handleId, aux = gen */
#define PZ_TAG_TABLE_PROXY  5   /* data = proxyId */
#define PZ_TAG_TABLE_NEW    6   /* unproxied Lua table */
#define PZ_TAG_FUNC_PROXY   7   /* data = proxyId */
#define PZ_TAG_FUNC_JAVA    8   /* data = javaFuncHandleId */
#define PZ_TAG_FUNC_NEW     9   /* unproxied Lua function */
#define PZ_TAG_THREAD_PROXY 10  /* data = proxyId */
#define PZ_TAG_THREAD_NEW   11  /* unproxied Lua thread */
#define PZ_TAG_FOREIGN_TAB  12  /* data = foreignHandleId */
#define PZ_TAG_REF          13  /* outbound only: data = pz_refs index */
#define PZ_TAG_SLOW         14  /* fallback to Lua stack / slow path */

#define PZ_MAX_INLINE_ARGS  16
#define PZ_MAX_CALL_DEPTH   128
#define PZ_UD_JAVA_HANDLE   1

/* 16-byte naturally aligned cross-boundary value slot. */
typedef struct PzVal {
  uint8_t  tag;
  uint8_t  flags;
  uint16_t pad;
  int32_t  aux;    /* string byte len, or userdata gen, or extra info */
  uint64_t data;   /* double bits, bool 0|1, id, ref, or const char* ptr */
} PzVal;

/* 304-byte per-depth call-frame staging area for Lua -> Java upcalls. */
typedef struct PzCallFrame {
  int32_t nargs;
  int32_t ret_count; /* >=0: staged in ret[0..ret_count-1]; -1: pushed on Lua stack (ret_aux) */
  int32_t ret_aux;   /* stack-pushed result count when ret_count == -1 */
  int32_t pad;
  PzVal   args[PZ_MAX_INLINE_ARGS];
  PzVal   ret[2];
} PzCallFrame;

/* Priority 7: 32-byte compact call-frame record for zero-Lua-alloc stack introspection. */
#define PZ_FRAME_LUA   0
#define PZ_FRAME_JAVA  1
#define PZ_FRAME_C     2

typedef struct PzFrameInfo {
  uint8_t  kind;     /* PZ_FRAME_* */
  uint8_t  pad[3];
  int32_t  line;     /* Lua currentline, or Java handleId */
  int32_t  src_len;  /* byte len of source string (0 if none) */
  int32_t  name_len; /* byte len of function name (0 if none) */
  uint64_t src_ptr;  /* const char* into GCproto->chunkname */
  uint64_t name_ptr; /* const char* into GCstr / static literal */
} PzFrameInfo;

/* Priority 7: Bulk wire codec error codes. */
#define PZ_WIRE_FALLBACK (-1)
#define PZ_WIRE_NESTING  (-2)
#define PZ_WIRE_OVERFLOW (-3)

/* Java upcall signature invoked by pz_c_dispatch. Returns >=0 on success, <0 to raise lua_error(L). */
typedef int32_t (*PzDispatchFn)(lua_State *L, int32_t handle_id, int32_t nargs, PzCallFrame *cf);

/* Priority 5: FFI-traceable leaf Java upcall signatures (NEVER touch lua_State* L). */
typedef double  (*PzLeaf0dFn)(int32_t leaf_id, int32_t self_id);
typedef double  (*PzLeaf1dFn)(int32_t leaf_id, int32_t self_id, double a0);
typedef double  (*PzLeaf2dFn)(int32_t leaf_id, int32_t self_id, double a0, double a1);
typedef double  (*PzLeaf4dFn)(int32_t leaf_id, int32_t self_id, double a0, double a1, double a2, double a3);
typedef int32_t (*PzLeaf0bFn)(int32_t leaf_id, int32_t self_id);
typedef double  (*PzLeafS1dFn)(int32_t leaf_id, double a0);
typedef double  (*PzLeafS2dFn)(int32_t leaf_id, double a0, double a1);
typedef double  (*PzLeafS3dFn)(int32_t leaf_id, double a0, double a1, double a2);

/* Internal GC & lifecycle hooks called from lj_gc.c, lj_state.c, lj_func.c, lj_udata.c. */
LJ_FUNC void lj_gc_marktv_ext(global_State *g, TValue *tv);
LJ_FUNC void pz_gc_mark(global_State *g);
LJ_FUNC void pz_gc_clearweak(global_State *g);
LJ_FUNC void pz_on_udata_free(global_State *g, GCudata *ud);
LJ_FUNC void pz_on_func_free(global_State *g, GCfunc *fn);
LJ_FUNC void pz_destroy(global_State *g);

#endif
