package pzluajit.vm;

import pzluajit.ffi.LuaJit;

import java.lang.foreign.MemorySegment;

import static pzluajit.ffi.LuaJit.LUA_REGISTRYINDEX;

/**
 * Flat-ref bundle for values exported by {@code bridge.lua}.
 * JavaFunction/userdata/forward-proxy caches now live natively in {@code PzState} (lj_pzbridge.c).
 */
final class BridgeRefs {
    final int defaultMt;
    final int gcFn;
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
    final int mkleaf;
    private int foreignNext;

    private BridgeRefs(MemorySegment l, int bridgeIdx) {
        this.defaultMt = refMember(l, bridgeIdx, "defaultMt");
        this.gcFn = refMember(l, bridgeIdx, "gcfn");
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
        this.mkleaf = refMember(l, bridgeIdx, "mkleaf");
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

    void pushDefaultMt(MemorySegment l) {
        LuaJit.pushRegistryRef(l, defaultMt);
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

    void pushMkleaf(MemorySegment l) {
        LuaJit.pushRegistryRef(l, mkleaf);
    }

    private static int refMember(MemorySegment l, int tableIdx, String name) {
        LuaJit.pushString(l, name);
        LuaJit.rawGet(l, tableIdx);
        return LuaJit.ref(l, LUA_REGISTRYINDEX);
    }
}
