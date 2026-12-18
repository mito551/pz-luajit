package pzluajit.vm;

import pzluajit.ffi.LuaJit;

import java.lang.foreign.MemorySegment;

import static pzluajit.ffi.LuaJit.LUA_REGISTRYINDEX;

/**
 * Registry reference bundle for all values exported by {@code bridge.lua} plus interned
 * metatable-probe string keys. Centralizes {@link LuaJit#pushRegistryRef} so bridge code
 * never threads raw registry index boilerplate across call sites.
 */
final class BridgeRefs {
    final int wrap;
    final int wrappedFuncs;
    final int javaFuncIds;
    final int userdataByHandle;
    final int defaultMt;
    final int gcFn;
    final int forwardProxyIds;
    final int protofn;
    final int tableget;
    final int tableset;
    final int tabclear;
    final int rebuild;
    final int slot;
    final int errcap;
    final int snapshot;
    final int costatus;
    final int tostr;
    final int foreignTables;
    final int foreignDispatch;
    final int newForeignFront;
    final int foreignKey;
    final int gcKey;
    private int foreignNext;

    private BridgeRefs(MemorySegment l, int bridgeIdx) {
        this.wrap = refMember(l, bridgeIdx, "wrap");
        this.wrappedFuncs = refMember(l, bridgeIdx, "wrappedFuncs");
        this.javaFuncIds = refMember(l, bridgeIdx, "javaFuncIds");
        this.userdataByHandle = refMember(l, bridgeIdx, "userdataByHandle");
        this.defaultMt = refMember(l, bridgeIdx, "defaultMt");
        this.gcFn = refMember(l, bridgeIdx, "gcfn");
        this.forwardProxyIds = refMember(l, bridgeIdx, "forwardProxyIds");
        this.protofn = refMember(l, bridgeIdx, "protofn");
        this.tableget = refMember(l, bridgeIdx, "tableget");
        this.tableset = refMember(l, bridgeIdx, "tableset");
        this.tabclear = refMember(l, bridgeIdx, "tabclear");
        this.rebuild = refMember(l, bridgeIdx, "rebuild");
        this.slot = refMember(l, bridgeIdx, "slot");
        this.errcap = refMember(l, bridgeIdx, "errcap");
        this.snapshot = refMember(l, bridgeIdx, "snapshot");
        this.costatus = refMember(l, bridgeIdx, "costatus");
        this.tostr = refMember(l, bridgeIdx, "tostr");
        this.foreignTables = refMember(l, bridgeIdx, "foreignTables");
        this.foreignDispatch = refMember(l, bridgeIdx, "foreignDispatch");
        this.newForeignFront = refMember(l, bridgeIdx, "newForeignFront");

        LuaJit.pushString(l, "__pzforeign");
        this.foreignKey = LuaJit.ref(l, LUA_REGISTRYINDEX);
        LuaJit.pushString(l, "__gc");
        this.gcKey = LuaJit.ref(l, LUA_REGISTRYINDEX);
    }

    static BridgeRefs capture(MemorySegment l, int bridgeIdx) {
        return new BridgeRefs(l, bridgeIdx);
    }

    void setForeignNext(int ref) {
        this.foreignNext = ref;
    }

    int foreignNext() {
        return foreignNext;
    }

    void push(MemorySegment l, int ref) {
        LuaJit.pushRegistryRef(l, ref);
    }

    void pushWrap(MemorySegment l) {
        LuaJit.pushRegistryRef(l, wrap);
    }

    void pushWrappedFuncs(MemorySegment l) {
        LuaJit.pushRegistryRef(l, wrappedFuncs);
    }

    void pushJavaFuncIds(MemorySegment l) {
        LuaJit.pushRegistryRef(l, javaFuncIds);
    }

    void pushUserdataByHandle(MemorySegment l) {
        LuaJit.pushRegistryRef(l, userdataByHandle);
    }

    void pushDefaultMt(MemorySegment l) {
        LuaJit.pushRegistryRef(l, defaultMt);
    }

    void pushGcFn(MemorySegment l) {
        LuaJit.pushRegistryRef(l, gcFn);
    }

    void pushForwardProxyIds(MemorySegment l) {
        LuaJit.pushRegistryRef(l, forwardProxyIds);
    }

    void pushProtofn(MemorySegment l) {
        LuaJit.pushRegistryRef(l, protofn);
    }

    void pushTabclear(MemorySegment l) {
        LuaJit.pushRegistryRef(l, tabclear);
    }

    void pushErrcap(MemorySegment l) {
        LuaJit.pushRegistryRef(l, errcap);
    }

    void pushForeignTables(MemorySegment l) {
        LuaJit.pushRegistryRef(l, foreignTables);
    }

    void pushForeignDispatch(MemorySegment l) {
        LuaJit.pushRegistryRef(l, foreignDispatch);
    }

    void pushNewForeignFront(MemorySegment l) {
        LuaJit.pushRegistryRef(l, newForeignFront);
    }

    void pushForeignKey(MemorySegment l) {
        LuaJit.pushRegistryRef(l, foreignKey);
    }

    void pushGcKey(MemorySegment l) {
        LuaJit.pushRegistryRef(l, gcKey);
    }

    private static int refMember(MemorySegment l, int tableIdx, String name) {
        LuaJit.pushString(l, name);
        LuaJit.rawGet(l, tableIdx);
        return LuaJit.ref(l, LUA_REGISTRYINDEX);
    }
}
