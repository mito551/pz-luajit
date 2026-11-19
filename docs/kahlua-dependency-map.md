# Project Zomboid Build 42 — Kahlua Dependency Map

Generated from `/home/mitori/Sonic/SteamLibrary/steamapps/common/ProjectZomboid/projectzomboid/projectzomboid.jar` via `javap` (no decompilation).

Replacement target: **LuaJIT** (steam `pz-luajit`). All strategies assume replacing Kahlua (se.krka.kahlua, org.luaj.kahluafork compiler) with LuaJIT plus a Java↔Lua bridge.

## 1. LuaManager fields (`zombie.Lua.LuaManager`)

| # | Field declaration | Descriptor/type |
|---|---|---|
| 1 | `private static final java.util.Set<java.lang.String> ALLOWED_FILE_EXTENSIONS;` | `Ljava/util/Set;` |
| 2 | `public static se.krka.kahlua.converter.KahluaConverterManager converterManager;` | `Lse/krka/kahlua/converter/KahluaConverterManager;` |
| 3 | `public static se.krka.kahlua.j2se.J2SEPlatform platform;` | `Lse/krka/kahlua/j2se/J2SEPlatform;` |
| 4 | `public static se.krka.kahlua.vm.KahluaTable env;` | `Lse/krka/kahlua/vm/KahluaTable;` |
| 5 | `public static se.krka.kahlua.vm.KahluaThread thread;` | `Lse/krka/kahlua/vm/KahluaThread;` |
| 6 | `public static se.krka.kahlua.vm.KahluaThread debugthread;` | `Lse/krka/kahlua/vm/KahluaThread;` |
| 7 | `public static se.krka.kahlua.integration.LuaCaller caller;` | `Lse/krka/kahlua/integration/LuaCaller;` |
| 8 | `public static se.krka.kahlua.integration.LuaCaller debugcaller;` | `Lse/krka/kahlua/integration/LuaCaller;` |
| 9 | `public static zombie.Lua.LuaManager$Exposer exposer;` | `Lzombie/Lua/LuaManager$Exposer;` |
| 10 | `public static java.util.List<java.lang.String> loaded;` | `Ljava/util/List;` |
| 11 | `private static final java.util.HashSet<java.lang.String> loading;` | `Ljava/util/HashSet;` |
| 12 | `public static java.util.HashMap<java.lang.String, java.lang.Object> loadedReturn;` | `Ljava/util/HashMap;` |
| 13 | `public static boolean checksumDone;` | `Z` |
| 14 | `public static java.util.List<java.lang.String> loadList;` | `Ljava/util/List;` |
| 15 | `private static final java.util.List<java.lang.String> paths;` | `Ljava/util/List;` |
| 16 | `private static final java.util.Map<java.lang.String, se.krka.kahlua.vm.LuaClosure> filenameToClosure;` | `Ljava/util/Map;` |
| 17 | `private static final java.util.HashMap<java.lang.String, java.lang.Object> luaFunctionMap;` | `Ljava/util/HashMap;` |
| 18 | `private static final java.util.HashMap<java.lang.String, java.lang.Object> luaTableMap;` | `Ljava/util/HashMap;` |
| 19 | `private static final java.util.HashMap<java.lang.String, zombie.core.textures.VideoTexture> videoTextures;` | `Ljava/util/HashMap;` |
| 20 | `private static zombie.Lua.KahluaArrayConverter arrayConverter;` | `Lzombie/Lua/KahluaArrayConverter;` |
| 21 | `private static final zombie.network.fields.character.PlayerID playerId;` | `Lzombie/network/fields/character/PlayerID;` |
| 22 | `private static final java.util.HashSet<se.krka.kahlua.vm.KahluaTable> s_wiping;` | `Ljava/util/HashSet;` |


Total fields: 22

## 2. LuaManager methods

| # | Method declaration | Descriptor |
|---|---|---|
| 1 | `public zombie.Lua.LuaManager();` | `()V` |
| 2 | `public static void outputTable(se.krka.kahlua.vm.KahluaTable, int);` | `(Lse/krka/kahlua/vm/KahluaTable;I)V` |
| 3 | `private static void wipeRecurse(se.krka.kahlua.vm.KahluaTable);` | `(Lse/krka/kahlua/vm/KahluaTable;)V` |
| 4 | `public static void init();` | `()V` |
| 5 | `public static void LoadDirBase(java.lang.String) throws java.lang.Exception;` | `(Ljava/lang/String;)V` |
| 6 | `public static void LoadDirBase(java.lang.String, boolean) throws java.lang.Exception;` | `(Ljava/lang/String;Z)V` |
| 7 | `public static void initChecksum() throws java.lang.Exception;` | `()V` |
| 8 | `public static void finishChecksum();` | `()V` |
| 9 | `public static void LoadDirBase() throws java.lang.Exception;` | `()V` |
| 10 | `public static void searchFolders(java.net.URI, java.io.File) throws java.io.IOException;` | `(Ljava/net/URI;Ljava/io/File;)V` |
| 11 | `public static java.lang.String getLuaCacheDir();` | `()Ljava/lang/String;` |
| 12 | `public static java.lang.String getSandboxCacheDir();` | `()Ljava/lang/String;` |
| 13 | `public static boolean isIndieStoneUrl(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 14 | `public static void fillContainer(zombie.inventory.ItemContainer, zombie.characters.IsoPlayer);` | `(Lzombie/inventory/ItemContainer;Lzombie/characters/IsoPlayer;)V` |
| 15 | `public static void updateOverlaySprite(zombie.iso.IsoObject);` | `(Lzombie/iso/IsoObject;)V` |
| 16 | `public static se.krka.kahlua.vm.LuaClosure getDotDelimitedClosure(java.lang.String);` | `(Ljava/lang/String;)Lse/krka/kahlua/vm/LuaClosure;` |
| 17 | `public static zombie.iso.IsoGridSquare AdjacentFreeTileFinder(zombie.iso.IsoGridSquare, zombie.characters.IsoPlayer);` | `(Lzombie/iso/IsoGridSquare;Lzombie/characters/IsoPlayer;)Lzombie/iso/IsoGridSquare;` |
| 18 | `public static java.lang.Object RunLua(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/Object;` |
| 19 | `public static java.lang.Object RunLua(java.lang.String, boolean);` | `(Ljava/lang/String;Z)Ljava/lang/Object;` |
| 20 | `private static java.lang.Object RunLuaInternal(java.lang.String, boolean);` | `(Ljava/lang/String;Z)Ljava/lang/Object;` |
| 21 | `public static java.lang.Object getFunctionObject(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/Object;` |
| 22 | `public static java.lang.Object getFunctionObject(java.lang.String, zombie.debug.DebugType);` | `(Ljava/lang/String;Lzombie/debug/DebugType;)Ljava/lang/Object;` |
| 23 | `public static java.lang.Object getTableObject(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/Object;` |
| 24 | `public static java.lang.Object getTableObject(java.lang.String, zombie.debug.DebugType);` | `(Ljava/lang/String;Lzombie/debug/DebugType;)Ljava/lang/Object;` |
| 25 | `public static java.lang.Object get(java.lang.Object);` | `(Ljava/lang/Object;)Ljava/lang/Object;` |
| 26 | `public static void call(java.lang.String, java.lang.Object);` | `(Ljava/lang/String;Ljava/lang/Object;)V` |
| 27 | `private static void exposeKeyboardKeys(se.krka.kahlua.vm.KahluaTable);` | `(Lse/krka/kahlua/vm/KahluaTable;)V` |
| 28 | `private static void exposeMouseButtons(se.krka.kahlua.vm.KahluaTable);` | `(Lse/krka/kahlua/vm/KahluaTable;)V` |
| 29 | `private static void exposeLuaCalendar();` | `()V` |
| 30 | `public static java.lang.String getHourMinuteJava();` | `()Ljava/lang/String;` |
| 31 | `public static void releaseAllVideoTextures();` | `()V` |
| 32 | `public static se.krka.kahlua.vm.KahluaTable copyTable(se.krka.kahlua.vm.KahluaTable);` | `(Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaTable;` |
| 33 | `public static se.krka.kahlua.vm.KahluaTable copyTable(se.krka.kahlua.vm.KahluaTable, se.krka.kahlua.vm.KahluaTable);` | `(Lse/krka/kahlua/vm/KahluaTable;Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaTable;` |
| 34 | `public static java.lang.StackTraceElement[] insertAnyLuaTraceElements(java.lang.StackTraceElement[]);` | `([Ljava/lang/StackTraceElement;)[Ljava/lang/StackTraceElement;` |
| 35 | `public static se.krka.kahlua.vm.LuaCallFrame[] getLuaStackTraceCallFrames(se.krka.kahlua.vm.Coroutine);` | `(Lse/krka/kahlua/vm/Coroutine;)[Lse/krka/kahlua/vm/LuaCallFrame;` |
| 36 | `public static java.lang.String[] getLuaStackTraceStrings(se.krka.kahlua.vm.Coroutine);` | `(Lse/krka/kahlua/vm/Coroutine;)[Ljava/lang/String;` |
| 37 | `public static java.lang.StackTraceElement[] getLuaStackStrace(se.krka.kahlua.vm.Coroutine);` | `(Lse/krka/kahlua/vm/Coroutine;)[Ljava/lang/StackTraceElement;` |
| 38 | `private static void validateReflectionAccess(java.lang.Object);` | `(Ljava/lang/Object;)V` |

Total methods: 38

## 3. LuaManager$GlobalObject (Lua global surface)

Fields: 7; Methods: 788.

### 3.1 Fields

| # | Field | Descriptor |
|---|---|---|
| 1 | `private static java.io.FileOutputStream outStream;` | `Ljava/io/FileOutputStream;` |
| 2 | `private static java.io.FileInputStream inStream;` | `Ljava/io/FileInputStream;` |
| 3 | `private static java.io.FileReader inFileReader;` | `Ljava/io/FileReader;` |
| 4 | `private static java.io.BufferedReader inBufferedReader;` | `Ljava/io/BufferedReader;` |
| 5 | `private static long timeLastRefresh;` | `J` |
| 6 | `private static final zombie.Lua.LuaManager$GlobalObject$TimSortComparator timSortComparator;` | `Lzombie/Lua/LuaManager$GlobalObject$TimSortComparator;` |
| 7 | `static final boolean $assertionsDisabled;` | `Z` |


### 3.2 Method list

| # | Method | Descriptor |
|---|---|---|
| 1 | `public zombie.Lua.LuaManager$GlobalObject();` | `()V` |
| 2 | `public static zombie.core.skinnedmodel.model.Model loadVehicleModel(java.lang.String, java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Lzombie/core/skinnedmodel/model/Model;` |
| 3 | `public static zombie.core.skinnedmodel.model.Model loadStaticZomboidModel(java.lang.String, java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Lzombie/core/skinnedmodel/model/Model;` |
| 4 | `public static zombie.core.skinnedmodel.model.Model loadSkinnedZomboidModel(java.lang.String, java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Lzombie/core/skinnedmodel/model/Model;` |
| 5 | `public static zombie.core.skinnedmodel.model.Model loadZomboidModel(java.lang.String, java.lang.String, java.lang.String, java.lang.String, boolean);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)Lzombie/core/skinnedmodel/model/Model;` |
| 6 | `public static void setModelMetaData(java.lang.String, java.lang.String, java.lang.String, java.lang.String, boolean);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)V` |
| 7 | `public static void reloadModelsMatching(java.lang.String);` | `(Ljava/lang/String;)V` |
| 8 | `public static zombie.radio.StorySounds.SLSoundManager getSLSoundManager();` | `()Lzombie/radio/StorySounds/SLSoundManager;` |
| 9 | `public static zombie.radio.RadioAPI getRadioAPI();` | `()Lzombie/radio/RadioAPI;` |
| 10 | `public static zombie.characters.IsoGameCharacter getBehaviourDebugPlayer();` | `()Lzombie/characters/IsoGameCharacter;` |
| 11 | `public static void setBehaviorStep(boolean);` | `(Z)V` |
| 12 | `public static zombie.iso.IsoPuddles getPuddlesManager();` | `()Lzombie/iso/IsoPuddles;` |
| 13 | `public static java.util.ArrayList<zombie.characters.animals.AnimalDefinitions> getAllAnimalsDefinitions();` | `()Ljava/util/ArrayList;` |
| 14 | `public static void setPuddles(float);` | `(F)V` |
| 15 | `public static float fastfloor(float);` | `(F)F` |
| 16 | `public static zombie.radio.ZomboidRadio getZomboidRadio();` | `()Lzombie/radio/ZomboidRadio;` |
| 17 | `public static java.lang.String getRandomUUID();` | `()Ljava/lang/String;` |
| 18 | `public static boolean sendItemListNet(zombie.characters.IsoPlayer, java.util.ArrayList<zombie.inventory.InventoryItem>, zombie.characters.IsoPlayer, java.lang.String, java.lang.String);` | `(Lzombie/characters/IsoPlayer;Ljava/util/ArrayList;Lzombie/characters/IsoPlayer;Ljava/lang/String;Ljava/lang/String;)Z` |
| 19 | `public static se.krka.kahlua.vm.KahluaTable convertToPZNetTable(se.krka.kahlua.vm.KahluaTable);` | `(Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaTable;` |
| 20 | `public static boolean instof(java.lang.Object, java.lang.String);` | `(Ljava/lang/Object;Ljava/lang/String;)Z` |
| 21 | `public static java.lang.String typeof(java.lang.Object);` | `(Ljava/lang/Object;)Ljava/lang/String;` |
| 22 | `public static java.lang.String getClassSimpleName(java.lang.Object);` | `(Ljava/lang/Object;)Ljava/lang/String;` |
| 23 | `public static void serverConnect(java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, boolean, boolean, int, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;ZZILjava/lang/String;)V` |
| 24 | `public static void serverConnectCoop(java.lang.String);` | `(Ljava/lang/String;)V` |
| 25 | `public static void sendPing();` | `()V` |
| 26 | `public static void connectionManagerLog(java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;)V` |
| 27 | `public static void forceDisconnect();` | `()V` |
| 28 | `public static boolean checkPermissions(zombie.characters.IsoPlayer, zombie.characters.Capability);` | `(Lzombie/characters/IsoPlayer;Lzombie/characters/Capability;)Z` |
| 29 | `public static void backToSinglePlayer();` | `()V` |
| 30 | `public static boolean isIngameState();` | `()Z` |
| 31 | `public static se.krka.kahlua.vm.KahluaTable getPerformanceLocal();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 32 | `public static se.krka.kahlua.vm.KahluaTable getNetworkLocal();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 33 | `public static se.krka.kahlua.vm.KahluaTable getGameLocal();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 34 | `public static se.krka.kahlua.vm.KahluaTable getPerformanceRemote();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 35 | `public static se.krka.kahlua.vm.KahluaTable getNetworkRemote();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 36 | `public static se.krka.kahlua.vm.KahluaTable getGameRemote();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 37 | `public static void toggleStatisticsTransmission();` | `()V` |
| 38 | `public static se.krka.kahlua.vm.KahluaTable getMPStatus();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 39 | `public static boolean canConnect();` | `()Z` |
| 40 | `public static java.lang.String getReconnectCountdownTimer();` | `()Ljava/lang/String;` |
| 41 | `public static void sendAnimalGenome(zombie.characters.animals.IsoAnimal);` | `(Lzombie/characters/animals/IsoAnimal;)V` |
| 42 | `public static zombie.characters.animals.IsoAnimal addAnimal(zombie.iso.IsoCell, int, int, int, java.lang.String, zombie.characters.animals.datas.AnimalBreed, boolean);` | `(Lzombie/iso/IsoCell;IIILjava/lang/String;Lzombie/characters/animals/datas/AnimalBreed;Z)Lzombie/characters/animals/IsoAnimal;` |
| 43 | `public static zombie.characters.animals.IsoAnimal addAnimal(zombie.iso.IsoCell, int, int, int, java.lang.String, zombie.characters.animals.datas.AnimalBreed);` | `(Lzombie/iso/IsoCell;IIILjava/lang/String;Lzombie/characters/animals/datas/AnimalBreed;)Lzombie/characters/animals/IsoAnimal;` |
| 44 | `public static void removeAnimal(int);` | `(I)V` |
| 45 | `public static zombie.characters.IsoGameCharacter getFakeAttacker();` | `()Lzombie/characters/IsoGameCharacter;` |
| 46 | `public static void sendHitZombie(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 47 | `public static void sendHitPlayer(zombie.characters.IsoPlayer, java.lang.String, java.lang.String);` | `(Lzombie/characters/IsoPlayer;Ljava/lang/String;Ljava/lang/String;)V` |
| 48 | `public static void sendHitVehicle(zombie.characters.IsoGameCharacter, java.lang.String, boolean, java.lang.String);` | `(Lzombie/characters/IsoGameCharacter;Ljava/lang/String;ZLjava/lang/String;)V` |
| 49 | `public static void requestUsers();` | `()V` |
| 50 | `public static void requestPVPEvents();` | `()V` |
| 51 | `public static void clearPVPEvents();` | `()V` |
| 52 | `public static java.util.ArrayList<zombie.characters.NetworkUser> getUsers();` | `()Ljava/util/ArrayList;` |
| 53 | `public static void networkUserAction(java.lang.String, java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V` |
| 54 | `public static void banUnbanUserAction(java.lang.String, java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V` |
| 55 | `public static void teleportUserAction(java.lang.String, java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V` |
| 56 | `public static void teleportToHimUserAction(java.lang.String, java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V` |
| 57 | `public static void requestRoles();` | `()V` |
| 58 | `public static java.util.ArrayList<zombie.characters.Role> getRoles();` | `()Ljava/util/ArrayList;` |
| 59 | `public static java.util.ArrayList<zombie.characters.Capability> getCapabilities();` | `()Ljava/util/ArrayList;` |
| 60 | `public static void addRole(java.lang.String);` | `(Ljava/lang/String;)V` |
| 61 | `public static void setupRole(zombie.characters.Role, java.lang.String, zombie.core.Color, se.krka.kahlua.vm.KahluaTable);` | `(Lzombie/characters/Role;Ljava/lang/String;Lzombie/core/Color;Lse/krka/kahlua/vm/KahluaTable;)V` |
| 62 | `public static void deleteRole(java.lang.String);` | `(Ljava/lang/String;)V` |
| 63 | `public static void setDefaultRoleFor(java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;)V` |
| 64 | `public static void moveRole(byte, java.lang.String);` | `(BLjava/lang/String;)V` |
| 65 | `public static zombie.network.WarManager$War getWarNearest();` | `()Lzombie/network/WarManager$War;` |
| 66 | `public static java.util.ArrayList<zombie.network.WarManager$War> getWars();` | `()Ljava/util/ArrayList;` |
| 67 | `public static zombie.iso.objects.IsoHutch getHutch(int, int, int);` | `(III)Lzombie/iso/objects/IsoHutch;` |
| 68 | `public static zombie.characters.animals.IsoAnimal getAnimal(int);` | `(I)Lzombie/characters/animals/IsoAnimal;` |
| 69 | `public static void sendAddAnimalFromHandsInTrailer(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle);` | `(Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;)V` |
| 70 | `public static void sendAddAnimalFromHandsInTrailer(zombie.iso.objects.IsoDeadBody, zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle);` | `(Lzombie/iso/objects/IsoDeadBody;Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;)V` |
| 71 | `public static void sendAddAnimalInTrailer(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle);` | `(Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;)V` |
| 72 | `public static void sendAddAnimalInTrailer(zombie.iso.objects.IsoDeadBody, zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle);` | `(Lzombie/iso/objects/IsoDeadBody;Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;)V` |
| 73 | `public static void sendRemoveAnimalFromTrailer(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle);` | `(Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;)V` |
| 74 | `public static void sendRemoveAndGrabAnimalFromTrailer(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle, zombie.inventory.InventoryItem);` | `(Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;Lzombie/inventory/InventoryItem;)V` |
| 75 | `public static void sendRemoveAndGrabAnimalFromTrailer(zombie.iso.objects.IsoDeadBody, zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle, zombie.inventory.InventoryItem);` | `(Lzombie/iso/objects/IsoDeadBody;Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;Lzombie/inventory/InventoryItem;)V` |
| 76 | `public static void sendPickupAnimal(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.inventory.types.AnimalInventoryItem);` | `(Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/inventory/types/AnimalInventoryItem;)V` |
| 77 | `public static void sendPickupAnimalFromTrap(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.inventory.types.AnimalInventoryItem);` | `(Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/inventory/types/AnimalInventoryItem;)V` |
| 78 | `public static void sendButcherAnimal(zombie.iso.objects.IsoDeadBody, zombie.characters.IsoPlayer);` | `(Lzombie/iso/objects/IsoDeadBody;Lzombie/characters/IsoPlayer;)V` |
| 79 | `public static void sendFeedAnimalFromHand(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.inventory.InventoryItem);` | `(Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/inventory/InventoryItem;)V` |
| 80 | `public static void sendHutchGrabAnimal(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.iso.IsoObject, zombie.inventory.InventoryItem);` | `(Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/iso/IsoObject;Lzombie/inventory/InventoryItem;)V` |
| 81 | `public static void sendHutchGrabCorpseAction(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.iso.IsoObject, zombie.inventory.InventoryItem);` | `(Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/iso/IsoObject;Lzombie/inventory/InventoryItem;)V` |
| 82 | `public static void sendHutchRemoveAnimalAction(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.iso.IsoObject);` | `(Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/iso/IsoObject;)V` |
| 83 | `public static void sendCorpse(zombie.iso.objects.IsoDeadBody);` | `(Lzombie/iso/objects/IsoDeadBody;)V` |
| 84 | `public static java.util.ArrayList<zombie.scripting.objects.Item> getAllItems();` | `()Ljava/util/ArrayList;` |
| 85 | `public static void scoreboardUpdate();` | `()V` |
| 86 | `public static void save(boolean);` | `(Z)V` |
| 87 | `public static void saveGame();` | `()V` |
| 88 | `public static java.util.ArrayList<zombie.scripting.objects.Recipe> getAllRecipes();` | `()Ljava/util/ArrayList;` |
| 89 | `public static void requestUserlog(java.lang.String);` | `(Ljava/lang/String;)V` |
| 90 | `public static void addUserlog(java.lang.String, java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V` |
| 91 | `public static void removeUserlog(java.lang.String, java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V` |
| 92 | `public static java.lang.String tabToX(java.lang.String, int);` | `(Ljava/lang/String;I)Ljava/lang/String;` |
| 93 | `public static boolean isType(java.lang.Object, java.lang.String);` | `(Ljava/lang/Object;Ljava/lang/String;)Z` |
| 94 | `public static float isoToScreenX(int, float, float, float);` | `(IFFF)F` |
| 95 | `public static float isoToScreenY(int, float, float, float);` | `(IFFF)F` |
| 96 | `public static float screenToIsoX(int, float, float, float);` | `(IFFF)F` |
| 97 | `public static float screenToIsoY(int, float, float, float);` | `(IFFF)F` |
| 98 | `public static zombie.BaseAmbientStreamManager getAmbientStreamManager();` | `()Lzombie/BaseAmbientStreamManager;` |
| 99 | `public static zombie.ai.sadisticAIDirector.SleepingEvent getSleepingEvent();` | `()Lzombie/ai/sadisticAIDirector/SleepingEvent;` |
| 100 | `public static void setPlayerButtonsActive(int, boolean);` | `(IZ)V` |
| 101 | `public static void setIgnoreInputsForDirection(int, boolean);` | `(IZ)V` |
| 102 | `public static void setJoypadIgnoreAim(int, boolean);` | `(IZ)V` |
| 103 | `public static void setJoypadIgnoreAimUntilCentered(int, boolean);` | `(IZ)V` |
| 104 | `public static void setActivePlayer(int);` | `(I)V` |
| 105 | `public static zombie.characters.IsoPlayer getPlayer();` | `()Lzombie/characters/IsoPlayer;` |
| 106 | `public static int getNumActivePlayers();` | `()I` |
| 107 | `public static void playServerSound(java.lang.String, zombie.iso.IsoGridSquare);` | `(Ljava/lang/String;Lzombie/iso/IsoGridSquare;)V` |
| 108 | `public static int getMaxActivePlayers();` | `()I` |
| 109 | `public static int getPlayerScreenLeft(int);` | `(I)I` |
| 110 | `public static int getPlayerScreenTop(int);` | `(I)I` |
| 111 | `public static int getPlayerScreenWidth(int);` | `(I)I` |
| 112 | `public static int getPlayerScreenHeight(int);` | `(I)I` |
| 113 | `public static zombie.characters.IsoPlayer getPlayerByOnlineID(int);` | `(I)Lzombie/characters/IsoPlayer;` |
| 114 | `public static void initUISystem();` | `()V` |
| 115 | `public static zombie.core.PerformanceSettings getPerformance();` | `()Lzombie/core/PerformanceSettings;` |
| 116 | `public static zombie.WorldSoundManager getWorldSoundManager();` | `()Lzombie/WorldSoundManager;` |
| 117 | `public static zombie.characters.animals.AnimalChunk getAnimalChunk(int, int);` | `(II)Lzombie/characters/animals/AnimalChunk;` |
| 118 | `public static void AddWorldSound(zombie.characters.IsoPlayer, int, int);` | `(Lzombie/characters/IsoPlayer;II)V` |
| 119 | `public static void AddNoiseToken(zombie.iso.IsoGridSquare, int);` | `(Lzombie/iso/IsoGridSquare;I)V` |
| 120 | `public static void pauseSoundAndMusic();` | `()V` |
| 121 | `public static void resumeSoundAndMusic();` | `()V` |
| 122 | `public static boolean isDemo();` | `()Z` |
| 123 | `public static long getTimeInMillis();` | `()J` |
| 124 | `public static se.krka.kahlua.vm.Coroutine getCurrentCoroutine();` | `()Lse/krka/kahlua/vm/Coroutine;` |
| 125 | `public static java.lang.Object reloadLuaFile(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/Object;` |
| 126 | `public static java.lang.Object reloadServerLuaFile(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/Object;` |
| 127 | `public static void setSpawnRegion(java.lang.String);` | `(Ljava/lang/String;)V` |
| 128 | `public static se.krka.kahlua.vm.KahluaTable getServerSpawnRegions();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 129 | `public static zombie.network.ServerOptions getServerOptions();` | `()Lzombie/network/ServerOptions;` |
| 130 | `public static java.lang.String getServerName();` | `()Ljava/lang/String;` |
| 131 | `public static java.lang.String getServerIP();` | `()Ljava/lang/String;` |
| 132 | `public static java.lang.String getServerPort();` | `()Ljava/lang/String;` |
| 133 | `public static boolean isShowConnectionInfo();` | `()Z` |
| 134 | `public static void setShowConnectionInfo(boolean);` | `(Z)V` |
| 135 | `public static boolean isShowServerInfo();` | `()Z` |
| 136 | `public static void setShowServerInfo(boolean);` | `(Z)V` |
| 137 | `public static zombie.characters.IsoPlayer getSpecificPlayer(int);` | `(I)Lzombie/characters/IsoPlayer;` |
| 138 | `public static float getCameraOffX();` | `()F` |
| 139 | `public static se.krka.kahlua.vm.KahluaTable getLatestSave();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 140 | `public static boolean isCurrentExecutionPoint(java.lang.String, int);` | `(Ljava/lang/String;I)Z` |
| 141 | `public static void toggleBreakOnChange(se.krka.kahlua.vm.KahluaTable, java.lang.Object);` | `(Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)V` |
| 142 | `public static boolean isDebugEnabled();` | `()Z` |
| 143 | `public static void toggleBreakOnRead(se.krka.kahlua.vm.KahluaTable, java.lang.Object);` | `(Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)V` |
| 144 | `public static void toggleBreakpoint(java.lang.String, int);` | `(Ljava/lang/String;I)V` |
| 145 | `public static void sendVisual(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 146 | `public static void sendSyncPlayerFields(zombie.characters.IsoPlayer, byte);` | `(Lzombie/characters/IsoPlayer;B)V` |
| 147 | `public static void sendClothing(zombie.characters.IsoPlayer, zombie.scripting.objects.ItemBodyLocation, zombie.inventory.InventoryItem);` | `(Lzombie/characters/IsoPlayer;Lzombie/scripting/objects/ItemBodyLocation;Lzombie/inventory/InventoryItem;)V` |
| 148 | `public static void syncVisuals(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 149 | `public static void syncClothingFields(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 150 | `public static void sendEquip(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 151 | `public static void sendDamage(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 152 | `public static void sendPlayerEffects(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 153 | `public static void sendItemStats(zombie.inventory.InventoryItem);` | `(Lzombie/inventory/InventoryItem;)V` |
| 154 | `public static boolean hasDataReadBreakpoint(se.krka.kahlua.vm.KahluaTable, java.lang.Object);` | `(Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)Z` |
| 155 | `public static boolean hasDataBreakpoint(se.krka.kahlua.vm.KahluaTable, java.lang.Object);` | `(Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)Z` |
| 156 | `public static boolean hasBreakpoint(java.lang.String, int);` | `(Ljava/lang/String;I)Z` |
| 157 | `public static int getLoadedLuaCount();` | `()I` |
| 158 | `public static java.lang.String getLoadedLua(int);` | `(I)Ljava/lang/String;` |
| 159 | `public static boolean isServer();` | `()Z` |
| 160 | `public static boolean isServerSoftReset();` | `()Z` |
| 161 | `public static boolean isClient();` | `()Z` |
| 162 | `public static boolean isMultiplayer();` | `()Z` |
| 163 | `public static boolean canSeePlayerStats();` | `()Z` |
| 164 | `public static java.lang.String getAccessLevel();` | `()Ljava/lang/String;` |
| 165 | `public static boolean haveAccess(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 166 | `public static java.util.ArrayList<zombie.characters.IsoPlayer> getOnlinePlayers();` | `()Ljava/util/ArrayList;` |
| 167 | `public static boolean getDebug();` | `()Z` |
| 168 | `public static float getCameraOffY();` | `()F` |
| 169 | `public static se.krka.kahlua.vm.KahluaTable createRegionFile();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 170 | `public static se.krka.kahlua.vm.KahluaTable getMapDirectoryTable();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 171 | `public static void deleteDatabase(java.lang.String);` | `(Ljava/lang/String;)V` |
| 172 | `public static void deleteSave(java.lang.String);` | `(Ljava/lang/String;)V` |
| 173 | `public static void sendPlayerExtraInfo(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 174 | `public static java.lang.String getServerAddressFromArgs();` | `()Ljava/lang/String;` |
| 175 | `public static java.lang.String getServerPasswordFromArgs();` | `()Ljava/lang/String;` |
| 176 | `public static java.lang.String getServerListFile();` | `()Ljava/lang/String;` |
| 177 | `public static void addServerToAccountList(zombie.network.Server);` | `(Lzombie/network/Server;)V` |
| 178 | `public static void updateServerToAccountList(zombie.network.Server);` | `(Lzombie/network/Server;)V` |
| 179 | `public static void deleteServerToAccountList(zombie.network.Server);` | `(Lzombie/network/Server;)V` |
| 180 | `public static void addAccountToAccountList(zombie.network.Server, zombie.network.Account);` | `(Lzombie/network/Server;Lzombie/network/Account;)V` |
| 181 | `public static void updateAccountToAccountList(zombie.network.Account);` | `(Lzombie/network/Account;)V` |
| 182 | `public static void deleteAccountToAccountList(zombie.network.Account);` | `(Lzombie/network/Account;)V` |
| 183 | `public static se.krka.kahlua.vm.KahluaTable getServerList();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 184 | `public static void ping(java.lang.String, java.lang.String, java.lang.String, java.lang.String, boolean);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)V` |
| 185 | `public static void getCustomizationData(java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, boolean);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)V` |
| 186 | `public static zombie.combat.CombatConfig getCombatConfig();` | `()Lzombie/combat/CombatConfig;` |
| 187 | `public static void stopPing();` | `()V` |
| 188 | `public static se.krka.kahlua.vm.KahluaTable transformIntoKahluaTable(java.util.HashMap<java.lang.Object, java.lang.Object>);` | `(Ljava/util/HashMap;)Lse/krka/kahlua/vm/KahluaTable;` |
| 189 | `public static java.util.ArrayList<java.io.File> getSaveDirectory(java.lang.String);` | `(Ljava/lang/String;)Ljava/util/ArrayList;` |
| 190 | `public static se.krka.kahlua.vm.KahluaTable getFullSaveDirectoryTable();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 191 | `public static java.lang.String getSaveName(java.io.File);` | `(Ljava/io/File;)Ljava/lang/String;` |
| 192 | `public static se.krka.kahlua.vm.KahluaTable getSaveDirectoryTable();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 193 | `public static java.lang.String getCurrentSaveName();` | `()Ljava/lang/String;` |
| 194 | `public static java.util.List<java.lang.String> getMods();` | `()Ljava/util/List;` |
| 195 | `public static void doChallenge(se.krka.kahlua.vm.KahluaTable);` | `(Lse/krka/kahlua/vm/KahluaTable;)V` |
| 196 | `public static void doTutorial(se.krka.kahlua.vm.KahluaTable);` | `(Lse/krka/kahlua/vm/KahluaTable;)V` |
| 197 | `public static void setMinMaxZombiesPerChunk(float, float);` | `(FF)V` |
| 198 | `public static void deleteAllGameModeSaves(java.lang.String);` | `(Ljava/lang/String;)V` |
| 199 | `public static void sledgeDestroy(zombie.iso.IsoObject);` | `(Lzombie/iso/IsoObject;)V` |
| 200 | `public static void getBannedIPs();` | `()V` |
| 201 | `public static void getBannedSteamIDs();` | `()V` |
| 202 | `public static void getTickets(java.lang.String);` | `(Ljava/lang/String;)V` |
| 203 | `public static void addTicket(java.lang.String, java.lang.String, int);` | `(Ljava/lang/String;Ljava/lang/String;I)V` |
| 204 | `public static void viewedTicket(java.lang.String, int);` | `(Ljava/lang/String;I)V` |
| 205 | `public static void removeTicket(int);` | `(I)V` |
| 206 | `public static void acceptFactionInvite(zombie.characters.Faction, java.lang.String, java.lang.String, boolean);` | `(Lzombie/characters/Faction;Ljava/lang/String;Ljava/lang/String;Z)V` |
| 207 | `public static void sendFactionChangeOwner(zombie.characters.Faction, java.lang.String);` | `(Lzombie/characters/Faction;Ljava/lang/String;)V` |
| 208 | `public static void sendFactionChangeTag(zombie.characters.Faction);` | `(Lzombie/characters/Faction;)V` |
| 209 | `public static void sendFactionChangeTitle(zombie.characters.Faction, java.lang.String);` | `(Lzombie/characters/Faction;Ljava/lang/String;)V` |
| 210 | `public static void sendFactionCreate(java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;)V` |
| 211 | `public static void sendFactionDisband(zombie.characters.Faction);` | `(Lzombie/characters/Faction;)V` |
| 212 | `public static void sendFactionInvite(zombie.characters.Faction, java.lang.String, java.lang.String);` | `(Lzombie/characters/Faction;Ljava/lang/String;Ljava/lang/String;)V` |
| 213 | `public static void sendFactionRemoveMember(zombie.characters.Faction, java.lang.String);` | `(Lzombie/characters/Faction;Ljava/lang/String;)V` |
| 214 | `public static void sendFactionStatsChange(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 215 | `public static void sendSafehouseInvite(zombie.iso.areas.SafeHouse, java.lang.String, java.lang.String);` | `(Lzombie/iso/areas/SafeHouse;Ljava/lang/String;Ljava/lang/String;)V` |
| 216 | `public static void acceptSafehouseInvite(zombie.iso.areas.SafeHouse, java.lang.String, java.lang.String, boolean);` | `(Lzombie/iso/areas/SafeHouse;Ljava/lang/String;Ljava/lang/String;Z)V` |
| 217 | `public static void sendSafehouseChangeMember(zombie.iso.areas.SafeHouse, java.lang.String);` | `(Lzombie/iso/areas/SafeHouse;Ljava/lang/String;)V` |
| 218 | `public static void sendSafehouseChangeOwner(zombie.iso.areas.SafeHouse, java.lang.String);` | `(Lzombie/iso/areas/SafeHouse;Ljava/lang/String;)V` |
| 219 | `public static void sendSafehouseChangeRespawn(zombie.iso.areas.SafeHouse, java.lang.String, boolean);` | `(Lzombie/iso/areas/SafeHouse;Ljava/lang/String;Z)V` |
| 220 | `public static void sendSafehouseChangeTitle(zombie.iso.areas.SafeHouse, java.lang.String);` | `(Lzombie/iso/areas/SafeHouse;Ljava/lang/String;)V` |
| 221 | `public static void sendSafezoneClaim(java.lang.String, int, int, int, int, java.lang.String);` | `(Ljava/lang/String;IIIILjava/lang/String;)V` |
| 222 | `public static void sendSafehouseClaim(zombie.iso.IsoGridSquare, zombie.characters.IsoPlayer, java.lang.String);` | `(Lzombie/iso/IsoGridSquare;Lzombie/characters/IsoPlayer;Ljava/lang/String;)V` |
| 223 | `public static void sendSafehouseRelease(zombie.iso.areas.SafeHouse);` | `(Lzombie/iso/areas/SafeHouse;)V` |
| 224 | `public static void createHordeFromTo(float, float, float, float, int);` | `(FFFFI)V` |
| 225 | `public static void createHordeInAreaTo(int, int, int, int, int, int, int);` | `(IIIIIII)V` |
| 226 | `public static void spawnHorde(float, float, float, float, float, int);` | `(FFFFFI)V` |
| 227 | `public static zombie.characters.IsoZombie createZombie(float, float, float, zombie.characters.SurvivorDesc, int, zombie.iso.IsoDirections);` | `(FFFLzombie/characters/SurvivorDesc;ILzombie/iso/IsoDirections;)Lzombie/characters/IsoZombie;` |
| 228 | `public static void triggerEvent(java.lang.String);` | `(Ljava/lang/String;)V` |
| 229 | `public static void triggerEvent(java.lang.String, java.lang.Object);` | `(Ljava/lang/String;Ljava/lang/Object;)V` |
| 230 | `public static void triggerEvent(java.lang.String, java.lang.Object, java.lang.Object);` | `(Ljava/lang/String;Ljava/lang/Object;Ljava/lang/Object;)V` |
| 231 | `public static void triggerEvent(java.lang.String, java.lang.Object, java.lang.Object, java.lang.Object);` | `(Ljava/lang/String;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V` |
| 232 | `public static void triggerEvent(java.lang.String, java.lang.Object, java.lang.Object, java.lang.Object, java.lang.Object);` | `(Ljava/lang/String;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V` |
| 233 | `public static void debugLuaTable(java.lang.Object, int);` | `(Ljava/lang/Object;I)V` |
| 234 | `public static void debugLuaTable(java.lang.Object);` | `(Ljava/lang/Object;)V` |
| 235 | `public static void sendItemsInContainer(zombie.iso.IsoObject, zombie.inventory.ItemContainer);` | `(Lzombie/iso/IsoObject;Lzombie/inventory/ItemContainer;)V` |
| 236 | `public static se.krka.kahlua.vm.KahluaTable getModDirectoryTable();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 237 | `public static zombie.gameStates.ChooseGameInfo$Mod getModInfoByID(java.lang.String);` | `(Ljava/lang/String;)Lzombie/gameStates/ChooseGameInfo$Mod;` |
| 238 | `public static zombie.gameStates.ChooseGameInfo$Mod getModInfo(java.lang.String);` | `(Ljava/lang/String;)Lzombie/gameStates/ChooseGameInfo$Mod;` |
| 239 | `public static java.util.ArrayList<java.lang.String> getMapFoldersForMod(java.lang.String);` | `(Ljava/lang/String;)Ljava/util/ArrayList;` |
| 240 | `public static boolean spawnpointsExistsForMod(java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;)Z` |
| 241 | `public static java.lang.String getFileSeparator();` | `()Ljava/lang/String;` |
| 242 | `public static zombie.scripting.ScriptManager getScriptManager();` | `()Lzombie/scripting/ScriptManager;` |
| 243 | `public static boolean checkSaveFolderExists(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 244 | `public static java.lang.String getAbsoluteSaveFolderName(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 245 | `public static boolean checkSaveFileExists(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 246 | `public static boolean checkSavePlayerExists();` | `()Z` |
| 247 | `public static boolean cacheFileExists(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 248 | `public static boolean fileExists(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 249 | `public static boolean serverFileExists(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 250 | `public static void takeScreenshot();` | `()V` |
| 251 | `public static void takeScreenshot(java.lang.String);` | `(Ljava/lang/String;)V` |
| 252 | `public static boolean checkStringPattern(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 253 | `public static zombie.inventory.InventoryItem instanceItem(zombie.scripting.objects.Item);` | `(Lzombie/scripting/objects/Item;)Lzombie/inventory/InventoryItem;` |
| 254 | `public static zombie.inventory.InventoryItem instanceItem(java.lang.String);` | `(Ljava/lang/String;)Lzombie/inventory/InventoryItem;` |
| 255 | `public static zombie.inventory.InventoryItem instanceItem(java.lang.String, float);` | `(Ljava/lang/String;F)Lzombie/inventory/InventoryItem;` |
| 256 | `public static zombie.inventory.InventoryItem instanceItem(zombie.scripting.objects.ItemKey);` | `(Lzombie/scripting/objects/ItemKey;)Lzombie/inventory/InventoryItem;` |
| 257 | `public static zombie.scripting.objects.Item createNewScriptItem(java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Lzombie/scripting/objects/Item;` |
| 258 | `public static zombie.scripting.objects.Item cloneItemType(java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;)Lzombie/scripting/objects/Item;` |
| 259 | `public static java.lang.String moduleDotType(java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;` |
| 260 | `public static java.lang.Object require(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/Object;` |
| 261 | `public static zombie.core.SpriteRenderer getRenderer();` | `()Lzombie/core/SpriteRenderer;` |
| 262 | `public static zombie.GameTime getGameTime();` | `()Lzombie/GameTime;` |
| 263 | `public static java.lang.Double getMaxPlayers();` | `()Ljava/lang/Double;` |
| 264 | `public static void callLua(java.lang.String, java.lang.Object);` | `(Ljava/lang/String;Ljava/lang/Object;)V` |
| 265 | `public static java.util.ArrayList<java.lang.Object> callLuaReturn(java.lang.String, java.util.ArrayList<java.lang.Object>);` | `(Ljava/lang/String;Ljava/util/ArrayList;)Ljava/util/ArrayList;` |
| 266 | `public static java.lang.Boolean callLuaBool(java.lang.String, java.lang.Object);` | `(Ljava/lang/String;Ljava/lang/Object;)Ljava/lang/Boolean;` |
| 267 | `public static zombie.iso.IsoWorld getWorld();` | `()Lzombie/iso/IsoWorld;` |
| 268 | `public static zombie.iso.IsoCell getCell();` | `()Lzombie/iso/IsoCell;` |
| 269 | `public static java.lang.Double getCellSizeInChunks();` | `()Ljava/lang/Double;` |
| 270 | `public static java.lang.Double getCellSizeInSquares();` | `()Ljava/lang/Double;` |
| 271 | `public static java.lang.Double getChunkSizeInSquares();` | `()Ljava/lang/Double;` |
| 272 | `public static java.lang.Double getMinimumWorldLevel();` | `()Ljava/lang/Double;` |
| 273 | `public static java.lang.Double getMaximumWorldLevel();` | `()Ljava/lang/Double;` |
| 274 | `public static zombie.SandboxOptions getSandboxOptions();` | `()Lzombie/SandboxOptions;` |
| 275 | `public static java.io.DataOutputStream getFileOutput(java.lang.String);` | `(Ljava/lang/String;)Ljava/io/DataOutputStream;` |
| 276 | `public static java.lang.String getLastStandPlayersDirectory();` | `()Ljava/lang/String;` |
| 277 | `public static java.util.List<java.lang.String> getLastStandPlayerFileNames();` | `()Ljava/util/List;` |
| 278 | `public static java.util.List<java.io.BufferedReader> getAllSavedPlayers() throws java.io.IOException;` | `()Ljava/util/List;` |
| 279 | `public static java.util.List<java.lang.String> getSandboxPresets();` | `()Ljava/util/List;` |
| 280 | `public static void deleteSandboxPreset(java.lang.String);` | `(Ljava/lang/String;)V` |
| 281 | `public static java.io.BufferedReader getFileReader(java.lang.String, boolean) throws java.io.IOException;` | `(Ljava/lang/String;Z)Ljava/io/BufferedReader;` |
| 282 | `public static java.io.BufferedReader getModFileReader(java.lang.String, java.lang.String, boolean) throws java.io.IOException;` | `(Ljava/lang/String;Ljava/lang/String;Z)Ljava/io/BufferedReader;` |
| 283 | `public static java.util.ArrayList<java.lang.String> listFilesInZomboidLuaDirectory(java.lang.String) throws java.io.IOException;` | `(Ljava/lang/String;)Ljava/util/ArrayList;` |
| 284 | `public static java.util.ArrayList<java.lang.String> listFilesInModDirectory(java.lang.String, java.lang.String) throws java.io.IOException;` | `(Ljava/lang/String;Ljava/lang/String;)Ljava/util/ArrayList;` |
| 285 | `private static void listFilesInDirectoryAux(java.lang.String, java.util.ArrayList<java.lang.String>) throws java.io.IOException;` | `(Ljava/lang/String;Ljava/util/ArrayList;)V` |
| 286 | `public static void refreshAnimSets(boolean);` | `(Z)V` |
| 287 | `public static void reloadActionGroups();` | `()V` |
| 288 | `public static zombie.Lua.LuaManager$GlobalObject$LuaFileWriter getModFileWriter(java.lang.String, java.lang.String, boolean, boolean);` | `(Ljava/lang/String;Ljava/lang/String;ZZ)Lzombie/Lua/LuaManager$GlobalObject$LuaFileWriter;` |
| 289 | `public static void updateFire();` | `()V` |
| 290 | `public static void deletePlayerFromDatabase(java.lang.String, java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V` |
| 291 | `public static boolean checkPlayerExistsInDatabase(java.lang.String, java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Z` |
| 292 | `public static void deletePlayerSave(java.lang.String);` | `(Ljava/lang/String;)V` |
| 293 | `public static int getControllerCount();` | `()I` |
| 294 | `public static boolean isControllerConnected(int);` | `(I)Z` |
| 295 | `public static java.lang.String getControllerGUID(int);` | `(I)Ljava/lang/String;` |
| 296 | `public static java.lang.String getControllerName(int);` | `(I)Ljava/lang/String;` |
| 297 | `public static float getControllerAxisValue(int, int);` | `(II)F` |
| 298 | `public static float getControllerDeadZone(int, int);` | `(II)F` |
| 299 | `public static void setControllerDeadZone(int, int, float);` | `(IIF)V` |
| 300 | `public static void saveControllerSettings(int);` | `(I)V` |
| 301 | `public static float getControllerPovX(int);` | `(I)F` |
| 302 | `public static float getControllerPovY(int);` | `(I)F` |
| 303 | `public static void reloadControllerConfigFiles();` | `()V` |
| 304 | `public static boolean isJoypadDown(int);` | `(I)Z` |
| 305 | `public static boolean isJoypadLTPressed(int);` | `(I)Z` |
| 306 | `public static boolean isJoypadRTPressed(int);` | `(I)Z` |
| 307 | `public static boolean isJoypadLeftStickButtonPressed(int);` | `(I)Z` |
| 308 | `public static boolean isJoypadRightStickButtonPressed(int);` | `(I)Z` |
| 309 | `public static float getJoypadAimingAxisX(int);` | `(I)F` |
| 310 | `public static float getJoypadAimingAxisY(int);` | `(I)F` |
| 311 | `public static float getJoypadMovementAxisX(int);` | `(I)F` |
| 312 | `public static float getJoypadMovementAxisY(int);` | `(I)F` |
| 313 | `public static boolean wasMouseActiveMoreRecentlyThanJoypad();` | `()Z` |
| 314 | `public static void activateJoypadOnSteamDeck();` | `()V` |
| 315 | `public static boolean reactivateJoypadAfterResetLua();` | `()Z` |
| 316 | `public static boolean isJoypadConnected(int);` | `(I)Z` |
| 317 | `private static void addPlayerToWorld(int, zombie.characters.IsoPlayer, boolean);` | `(ILzombie/characters/IsoPlayer;Z)V` |
| 318 | `public static int toInt(double);` | `(D)I` |
| 319 | `public static java.lang.String getClientUsername();` | `()Ljava/lang/String;` |
| 320 | `private static void assignUsername(zombie.characters.IsoPlayer, int, java.lang.String);` | `(Lzombie/characters/IsoPlayer;ILjava/lang/String;)V` |
| 321 | `public static void setPlayerJoypad(int, int, zombie.characters.IsoPlayer, java.lang.String, boolean);` | `(IILzombie/characters/IsoPlayer;Ljava/lang/String;Z)V` |
| 322 | `public static void setPlayerMouse(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 323 | `public static void revertToKeyboardAndMouse();` | `()V` |
| 324 | `public static void revertToKeyboardAndMouseFromMainMenu();` | `()V` |
| 325 | `public static boolean isJoypadUp(int);` | `(I)Z` |
| 326 | `public static boolean isJoypadLeft(int);` | `(I)Z` |
| 327 | `public static boolean isJoypadRight(int);` | `(I)Z` |
| 328 | `public static boolean isJoypadLBPressed(int);` | `(I)Z` |
| 329 | `public static boolean isJoypadRBPressed(int);` | `(I)Z` |
| 330 | `public static int getButtonCount(int);` | `(I)I` |
| 331 | `public static void setDebugToggleControllerPluggedIn(int);` | `(I)V` |
| 332 | `public static java.lang.String lineSeparator();` | `()Ljava/lang/String;` |
| 333 | `public static zombie.Lua.LuaManager$GlobalObject$LuaFileWriter getFileWriter(java.lang.String, boolean, boolean);` | `(Ljava/lang/String;ZZ)Lzombie/Lua/LuaManager$GlobalObject$LuaFileWriter;` |
| 334 | `public static void createStory(java.lang.String);` | `(Ljava/lang/String;)V` |
| 335 | `public static void createWorld(java.lang.String);` | `(Ljava/lang/String;)V` |
| 336 | `public static java.lang.String sanitizeWorldName(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 337 | `public static void forceChangeState(zombie.gameStates.GameState);` | `(Lzombie/gameStates/GameState;)V` |
| 338 | `public static void endFileOutput();` | `()V` |
| 339 | `public static java.io.DataInputStream getFileInput(java.lang.String);` | `(Ljava/lang/String;)Ljava/io/DataInputStream;` |
| 340 | `public static java.io.DataInputStream getGameFilesInput(java.lang.String);` | `(Ljava/lang/String;)Ljava/io/DataInputStream;` |
| 341 | `public static java.io.BufferedReader getGameFilesTextInput(java.lang.String);` | `(Ljava/lang/String;)Ljava/io/BufferedReader;` |
| 342 | `public static void endTextFileInput();` | `()V` |
| 343 | `public static void endFileInput();` | `()V` |
| 344 | `public static se.krka.kahlua.vm.KahluaTable getFunctionsForFile(java.lang.String);` | `(Ljava/lang/String;)Lse/krka/kahlua/vm/KahluaTable;` |
| 345 | `public static int getLineNumber(se.krka.kahlua.vm.LuaCallFrame);` | `(Lse/krka/kahlua/vm/LuaCallFrame;)I` |
| 346 | `public static double ZombRand(double);` | `(D)D` |
| 347 | `public static double ZombRandBetween(double, double);` | `(DD)D` |
| 348 | `public static double ZombRand(double, double);` | `(DD)D` |
| 349 | `public static float ZombRandFloat(float, float);` | `(FF)F` |
| 350 | `public static java.lang.String getShortenedFilename(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 351 | `public static boolean isKeyDown(int);` | `(I)Z` |
| 352 | `public static boolean isKeyDown(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 353 | `public static boolean isKeyDown(zombie.input.KeybindId);` | `(Lzombie/input/KeybindId;)Z` |
| 354 | `public static boolean wasKeyDown(int);` | `(I)Z` |
| 355 | `public static boolean wasKeyDown(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 356 | `public static boolean wasKeyDown(zombie.input.KeybindId);` | `(Lzombie/input/KeybindId;)Z` |
| 357 | `public static boolean isKeyPressed(int);` | `(I)Z` |
| 358 | `public static boolean isKeyPressed(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 359 | `public static boolean isKeyPressed(zombie.input.KeybindId);` | `(Lzombie/input/KeybindId;)Z` |
| 360 | `public static zombie.audio.BaseSoundBank getBaseSoundBank();` | `()Lzombie/audio/BaseSoundBank;` |
| 361 | `public static zombie.audio.BaseSoundBank getFMODSoundBank();` | `()Lzombie/audio/BaseSoundBank;` |
| 362 | `public static boolean isSoundPlaying(java.lang.Object);` | `(Ljava/lang/Object;)Z` |
| 363 | `public static void stopSound(long);` | `(J)V` |
| 364 | `public static boolean isShiftKeyDown();` | `()Z` |
| 365 | `public static boolean isCtrlKeyDown();` | `()Z` |
| 366 | `public static boolean isAltKeyDown();` | `()Z` |
| 367 | `public static boolean isMetaKeyDown();` | `()Z` |
| 368 | `public static void setZoomLevels(java.lang.Double...);` | `([Ljava/lang/Double;)V` |
| 369 | `public static zombie.core.Core getCore();` | `()Lzombie/core/Core;` |
| 370 | `public static boolean isAnimationRecorderActive();` | `()Z` |
| 371 | `public static void setAnimationRecorderActive(boolean);` | `(Z)V` |
| 372 | `public static java.lang.String getISUIStackTrace(int);` | `(I)Ljava/lang/String;` |
| 373 | `public static java.lang.String getGameVersion();` | `()Ljava/lang/String;` |
| 374 | `public static zombie.core.GameVersion getBreakModGameVersion();` | `()Lzombie/core/GameVersion;` |
| 375 | `public static zombie.iso.IsoGridSquare getSquare(double, double, double);` | `(DDD)Lzombie/iso/IsoGridSquare;` |
| 376 | `public static zombie.debug.DebugOptions getDebugOptions();` | `()Lzombie/debug/DebugOptions;` |
| 377 | `public static void setShowPausedMessage(boolean);` | `(Z)V` |
| 378 | `public static java.lang.String getFilenameOfCallframe(se.krka.kahlua.vm.LuaCallFrame);` | `(Lse/krka/kahlua/vm/LuaCallFrame;)Ljava/lang/String;` |
| 379 | `public static java.lang.String getFilenameOfClosure(se.krka.kahlua.vm.LuaClosure);` | `(Lse/krka/kahlua/vm/LuaClosure;)Ljava/lang/String;` |
| 380 | `public static int getFirstLineOfClosure(se.krka.kahlua.vm.LuaClosure);` | `(Lse/krka/kahlua/vm/LuaClosure;)I` |
| 381 | `public static int getLocalVarCount(se.krka.kahlua.vm.Coroutine);` | `(Lse/krka/kahlua/vm/Coroutine;)I` |
| 382 | `public static int getLocalVarCount(se.krka.kahlua.vm.LuaCallFrame);` | `(Lse/krka/kahlua/vm/LuaCallFrame;)I` |
| 383 | `public static boolean isSystemLinux();` | `()Z` |
| 384 | `public static boolean isSystemMacOS();` | `()Z` |
| 385 | `public static boolean isSystemWindows();` | `()Z` |
| 386 | `public static boolean isModActive(zombie.gameStates.ChooseGameInfo$Mod);` | `(Lzombie/gameStates/ChooseGameInfo$Mod;)Z` |
| 387 | `public static void openURl(java.lang.String);` | `(Ljava/lang/String;)V` |
| 388 | `public static boolean isDesktopOpenSupported();` | `()Z` |
| 389 | `public static void showFolderInDesktop(java.lang.String);` | `(Ljava/lang/String;)V` |
| 390 | `public static java.util.List<java.lang.String> getActivatedMods();` | `()Ljava/util/List;` |
| 391 | `public static void toggleModActive(zombie.gameStates.ChooseGameInfo$Mod, boolean);` | `(Lzombie/gameStates/ChooseGameInfo$Mod;Z)V` |
| 392 | `public static void saveModsFile();` | `()V` |
| 393 | `private static void deleteSavefileFilesMatching(java.io.File, java.lang.String);` | `(Ljava/io/File;Ljava/lang/String;)V` |
| 394 | `private static void deleteSavefileFilesMatchingInSubdirectories(java.io.File, java.lang.String);` | `(Ljava/io/File;Ljava/lang/String;)V` |
| 395 | `public static void manipulateSavefile(java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;)V` |
| 396 | `public static java.lang.String getLocalVarName(se.krka.kahlua.vm.Coroutine, int);` | `(Lse/krka/kahlua/vm/Coroutine;I)Ljava/lang/String;` |
| 397 | `public static java.lang.String getLocalVarName(se.krka.kahlua.vm.LuaCallFrame, int);` | `(Lse/krka/kahlua/vm/LuaCallFrame;I)Ljava/lang/String;` |
| 398 | `public static int getLocalVarStack(se.krka.kahlua.vm.Coroutine, int);` | `(Lse/krka/kahlua/vm/Coroutine;I)I` |
| 399 | `public static int getLocalVarStackIndex(se.krka.kahlua.vm.LuaCallFrame, int);` | `(Lse/krka/kahlua/vm/LuaCallFrame;I)I` |
| 400 | `public static int getCallframeTop(se.krka.kahlua.vm.Coroutine);` | `(Lse/krka/kahlua/vm/Coroutine;)I` |
| 401 | `public static int getCoroutineTop(se.krka.kahlua.vm.Coroutine);` | `(Lse/krka/kahlua/vm/Coroutine;)I` |
| 402 | `public static java.lang.Object getCoroutineObjStack(se.krka.kahlua.vm.Coroutine, int);` | `(Lse/krka/kahlua/vm/Coroutine;I)Ljava/lang/Object;` |
| 403 | `public static java.lang.Object getCoroutineObjStackWithBase(se.krka.kahlua.vm.Coroutine, int);` | `(Lse/krka/kahlua/vm/Coroutine;I)Ljava/lang/Object;` |
| 404 | `public static java.lang.String localVarName(se.krka.kahlua.vm.Coroutine, int);` | `(Lse/krka/kahlua/vm/Coroutine;I)Ljava/lang/String;` |
| 405 | `public static se.krka.kahlua.vm.LuaCallFrame getCoroutineCallframeStack(se.krka.kahlua.vm.Coroutine, int);` | `(Lse/krka/kahlua/vm/Coroutine;I)Lse/krka/kahlua/vm/LuaCallFrame;` |
| 406 | `public static java.util.ArrayList<java.lang.String> getLuaStackTrace();` | `()Ljava/util/ArrayList;` |
| 407 | `public static void createTile(java.lang.String, zombie.iso.IsoGridSquare);` | `(Ljava/lang/String;Lzombie/iso/IsoGridSquare;)V` |
| 408 | `public static int getNumClassFunctions(java.lang.Object);` | `(Ljava/lang/Object;)I` |
| 409 | `public static java.lang.reflect.Method getClassFunction(java.lang.Object, int);` | `(Ljava/lang/Object;I)Ljava/lang/reflect/Method;` |
| 410 | `public static int getNumClassFields(java.lang.Object);` | `(Ljava/lang/Object;)I` |
| 411 | `public static java.lang.reflect.Field getClassField(java.lang.Object, int);` | `(Ljava/lang/Object;I)Ljava/lang/reflect/Field;` |
| 412 | `public static zombie.iso.IsoDirections getDirectionTo(zombie.characters.IsoGameCharacter, zombie.iso.IsoObject);` | `(Lzombie/characters/IsoGameCharacter;Lzombie/iso/IsoObject;)Lzombie/iso/IsoDirections;` |
| 413 | `public static float translatePointXInOverheadMapToWindow(float, zombie.ui.UIElement, float, float);` | `(FLzombie/ui/UIElement;FF)F` |
| 414 | `public static float translatePointYInOverheadMapToWindow(float, zombie.ui.UIElement, float, float);` | `(FLzombie/ui/UIElement;FF)F` |
| 415 | `public static float translatePointXInOverheadMapToWorld(float, zombie.ui.UIElement, float, float);` | `(FLzombie/ui/UIElement;FF)F` |
| 416 | `public static float translatePointYInOverheadMapToWorld(float, zombie.ui.UIElement, float, float);` | `(FLzombie/ui/UIElement;FF)F` |
| 417 | `public static void drawOverheadMap(zombie.ui.UIElement, int, float, float, float);` | `(Lzombie/ui/UIElement;IFFF)V` |
| 418 | `public static void assaultPlayer();` | `()V` |
| 419 | `public static zombie.iso.areas.isoregion.IsoRegionsRenderer isoRegionsRenderer();` | `()Lzombie/iso/areas/isoregion/IsoRegionsRenderer;` |
| 420 | `public static zombie.popman.ZombiePopulationRenderer zpopNewRenderer();` | `()Lzombie/popman/ZombiePopulationRenderer;` |
| 421 | `public static void zpopSpawnTimeToZero(int, int);` | `(II)V` |
| 422 | `public static void zpopClearZombies(int, int);` | `(II)V` |
| 423 | `public static void zpopSpawnNow(int, int);` | `(II)V` |
| 424 | `public static void addVirtualZombie(int, int);` | `(II)V` |
| 425 | `public static void luaDebug();` | `()V` |
| 426 | `public static void setAggroTarget(int, int, int);` | `(III)V` |
| 427 | `public static void debugFullyStreamedIn(int, int);` | `(II)V` |
| 428 | `public static java.lang.Object getClassFieldVal(java.lang.Object, java.lang.reflect.Field);` | `(Ljava/lang/Object;Ljava/lang/reflect/Field;)Ljava/lang/Object;` |
| 429 | `public static java.lang.String getMethodParameter(java.lang.reflect.Method, int);` | `(Ljava/lang/reflect/Method;I)Ljava/lang/String;` |
| 430 | `public static int getMethodParameterCount(java.lang.reflect.Method);` | `(Ljava/lang/reflect/Method;)I` |
| 431 | `public static void breakpoint();` | `()V` |
| 432 | `public static int getLuaDebuggerErrorCount();` | `()I` |
| 433 | `public static java.util.ArrayList<java.lang.String> getLuaDebuggerErrors();` | `()Ljava/util/ArrayList;` |
| 434 | `public static void doLuaDebuggerAction(java.lang.String);` | `(Ljava/lang/String;)V` |
| 435 | `public static boolean isQuitCooldown();` | `()Z` |
| 436 | `public static int getGameSpeed();` | `()I` |
| 437 | `public static void setGameSpeed(int);` | `(I)V` |
| 438 | `public static void stepForward();` | `()V` |
| 439 | `public static boolean isGamePaused();` | `()Z` |
| 440 | `public static int getMouseXScaled();` | `()I` |
| 441 | `public static int getMouseYScaled();` | `()I` |
| 442 | `public static int getMouseX();` | `()I` |
| 443 | `public static void setMouseXY(int, int);` | `(II)V` |
| 444 | `public static boolean isMouseButtonDown(int);` | `(I)Z` |
| 445 | `public static boolean isMouseButtonPressed(int);` | `(I)Z` |
| 446 | `public static int getMouseY();` | `()I` |
| 447 | `public static zombie.BaseSoundManager getSoundManager();` | `()Lzombie/BaseSoundManager;` |
| 448 | `public static java.lang.String getLastPlayedDate(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 449 | `public static zombie.core.textures.Texture getTextureFromSaveDir(java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;)Lzombie/core/textures/Texture;` |
| 450 | `public static se.krka.kahlua.vm.KahluaTable getSaveInfo(java.lang.String);` | `(Ljava/lang/String;)Lse/krka/kahlua/vm/KahluaTable;` |
| 451 | `public static boolean renameSaveFile(java.lang.String, java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Z` |
| 452 | `private static boolean isInvalidForRenameSavefile(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 453 | `public static void setSavefilePlayer1(java.lang.String, java.lang.String, int);` | `(Ljava/lang/String;Ljava/lang/String;I)V` |
| 454 | `public static int getServerSavedWorldVersion(java.lang.String);` | `(Ljava/lang/String;)I` |
| 455 | `public static se.krka.kahlua.vm.KahluaTable getZombieInfo(zombie.characters.IsoZombie);` | `(Lzombie/characters/IsoZombie;)Lse/krka/kahlua/vm/KahluaTable;` |
| 456 | `public static se.krka.kahlua.vm.KahluaTable getPlayerInfo(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)Lse/krka/kahlua/vm/KahluaTable;` |
| 457 | `public static se.krka.kahlua.vm.KahluaTable getMapInfo(java.lang.String);` | `(Ljava/lang/String;)Lse/krka/kahlua/vm/KahluaTable;` |
| 458 | `public static se.krka.kahlua.vm.KahluaTable getVehicleInfo(zombie.vehicles.BaseVehicle);` | `(Lzombie/vehicles/BaseVehicle;)Lse/krka/kahlua/vm/KahluaTable;` |
| 459 | `public static java.util.ArrayList<java.lang.String> getLotDirectories();` | `()Ljava/util/ArrayList;` |
| 460 | `public static void useTextureFiltering(boolean);` | `(Z)V` |
| 461 | `public static zombie.core.textures.Texture getTexture(java.lang.String);` | `(Ljava/lang/String;)Lzombie/core/textures/Texture;` |
| 462 | `public static zombie.core.textures.Texture tryGetTexture(java.lang.String);` | `(Ljava/lang/String;)Lzombie/core/textures/Texture;` |
| 463 | `public static void sendSecretKey(java.lang.String, java.lang.String, java.lang.String, int, java.lang.String, boolean, int, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;ILjava/lang/String;ZILjava/lang/String;)V` |
| 464 | `public static void stopSendSecretKey();` | `()V` |
| 465 | `public static java.lang.String generateSecretKey();` | `()Ljava/lang/String;` |
| 466 | `public static void sendGoogleAuth(java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;)V` |
| 467 | `public static zombie.core.textures.Texture createQRCodeTex(java.lang.String, java.lang.String) throws com.google.zxing.WriterException;` | `(Ljava/lang/String;Ljava/lang/String;)Lzombie/core/textures/Texture;` |
| 468 | `public static zombie.core.textures.VideoTexture getVideo(java.lang.String, int, int);` | `(Ljava/lang/String;II)Lzombie/core/textures/VideoTexture;` |
| 469 | `private static boolean hasRelativePath(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 470 | `public static zombie.ui.TextManager getTextManager();` | `()Lzombie/ui/TextManager;` |
| 471 | `public static void setProgressBarValue(zombie.characters.IsoPlayer, int);` | `(Lzombie/characters/IsoPlayer;I)V` |
| 472 | `public static java.lang.String getText(java.lang.String, java.lang.Object...);` | `(Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;` |
| 473 | `public static java.lang.String getTextOrNull(java.lang.String, java.lang.Object...);` | `(Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;` |
| 474 | `public static java.lang.String getItemText(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 475 | `public static java.lang.String getTextMediaEN(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 476 | `public static java.lang.String getItemNameFromFullType(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 477 | `public static zombie.scripting.objects.Item getItem(java.lang.String);` | `(Ljava/lang/String;)Lzombie/scripting/objects/Item;` |
| 478 | `public static java.lang.String getItemStaticModel(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 479 | `public static boolean isItemFood(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 480 | `public static java.lang.String getItemFoodType(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 481 | `public static boolean isItemFresh(java.lang.String, float);` | `(Ljava/lang/String;F)Z` |
| 482 | `public static int getItemCount(java.lang.String);` | `(Ljava/lang/String;)I` |
| 483 | `public static float getItemWeight(java.lang.String);` | `(Ljava/lang/String;)F` |
| 484 | `public static float getItemActualWeight(java.lang.String);` | `(Ljava/lang/String;)F` |
| 485 | `public static int getItemConditionMax(java.lang.String);` | `(Ljava/lang/String;)I` |
| 486 | `public static java.lang.String getItemEvolvedRecipeName(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 487 | `public static boolean hasItemTag(java.lang.String, zombie.scripting.objects.ItemTag);` | `(Ljava/lang/String;Lzombie/scripting/objects/ItemTag;)Z` |
| 488 | `public static java.lang.String getItemDisplayName(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 489 | `public static java.lang.String getItemName(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 490 | `public static java.lang.String getItemTextureName(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 491 | `private static java.lang.String getItemTextureColor(zombie.scripting.objects.Item, java.lang.String);` | `(Lzombie/scripting/objects/Item;Ljava/lang/String;)Ljava/lang/String;` |
| 492 | `public static java.util.ArrayList<zombie.characters.animals.AnimalTracks> getAndFindNearestTracks(zombie.characters.IsoGameCharacter);` | `(Lzombie/characters/IsoGameCharacter;)Ljava/util/ArrayList;` |
| 493 | `public static zombie.core.textures.Texture getItemTex(java.lang.String);` | `(Ljava/lang/String;)Lzombie/core/textures/Texture;` |
| 494 | `public static java.lang.String getRecipeDisplayName(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 495 | `public static java.lang.String getMyDocumentFolder();` | `()Ljava/lang/String;` |
| 496 | `public static zombie.iso.sprite.IsoSpriteManager getSpriteManager(java.lang.String);` | `(Ljava/lang/String;)Lzombie/iso/sprite/IsoSpriteManager;` |
| 497 | `public static zombie.iso.sprite.IsoSprite getSprite(java.lang.String);` | `(Ljava/lang/String;)Lzombie/iso/sprite/IsoSprite;` |
| 498 | `public static void getServerModData();` | `()V` |
| 499 | `public static boolean isXBOXController();` | `()Z` |
| 500 | `public static boolean isPlaystationController(int);` | `(I)Z` |
| 501 | `public static void sendClientCommand(java.lang.String, java.lang.String, se.krka.kahlua.vm.KahluaTable);` | `(Ljava/lang/String;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)V` |
| 502 | `public static void sendClientCommand(zombie.characters.IsoPlayer, java.lang.String, java.lang.String, se.krka.kahlua.vm.KahluaTable);` | `(Lzombie/characters/IsoPlayer;Ljava/lang/String;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)V` |
| 503 | `public static void sendServerCommand(java.lang.String, java.lang.String, se.krka.kahlua.vm.KahluaTable);` | `(Ljava/lang/String;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)V` |
| 504 | `public static void sendServerCommand(zombie.characters.IsoPlayer, java.lang.String, java.lang.String, se.krka.kahlua.vm.KahluaTable);` | `(Lzombie/characters/IsoPlayer;Ljava/lang/String;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)V` |
| 505 | `public void sendServerCommandV(java.lang.String, java.lang.String, java.lang.Object...);` | `(Ljava/lang/String;Ljava/lang/String;[Ljava/lang/Object;)V` |
| 506 | `public void sendClientCommandV(zombie.characters.IsoPlayer, java.lang.String, java.lang.String, java.lang.Object...);` | `(Lzombie/characters/IsoPlayer;Ljava/lang/String;Ljava/lang/String;[Ljava/lang/Object;)V` |
| 507 | `public static void addVariableToSyncList(java.lang.String);` | `(Ljava/lang/String;)V` |
| 508 | `public static java.lang.String getOnlineUsername();` | `()Ljava/lang/String;` |
| 509 | `public static boolean isValidUserName(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 510 | `public static java.lang.String getHourMinute();` | `()Ljava/lang/String;` |
| 511 | `public static void SendCommandToServer(java.lang.String);` | `(Ljava/lang/String;)V` |
| 512 | `public static boolean isAdmin();` | `()Z` |
| 513 | `public static boolean canModifyPlayerScoreboard();` | `()Z` |
| 514 | `public static boolean isAccessLevel(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 515 | `public static void sendHumanVisual(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 516 | `public static void stopFire(java.lang.Object);` | `(Ljava/lang/Object;)V` |
| 517 | `public static se.krka.kahlua.vm.KahluaTable sortBrowserList(se.krka.kahlua.j2se.KahluaTableImpl, java.lang.String, boolean, se.krka.kahlua.j2se.KahluaTableImpl);` | `(Lse/krka/kahlua/j2se/KahluaTableImpl;Ljava/lang/String;ZLse/krka/kahlua/j2se/KahluaTableImpl;)Lse/krka/kahlua/vm/KahluaTable;` |
| 518 | `public static zombie.network.GameClient getGameClient();` | `()Lzombie/network/GameClient;` |
| 519 | `public static void sendRequestInventory(int, java.lang.String);` | `(ILjava/lang/String;)V` |
| 520 | `public static void InvMngGetItem(long, java.lang.String, int, java.lang.String);` | `(JLjava/lang/String;ILjava/lang/String;)V` |
| 521 | `public static void InvMngRemoveItem(long, int, java.lang.String);` | `(JILjava/lang/String;)V` |
| 522 | `public static void InvMngUpdateItem(zombie.inventory.InventoryItem, int);` | `(Lzombie/inventory/InventoryItem;I)V` |
| 523 | `public static java.util.ArrayList<zombie.characters.IsoPlayer> getConnectedPlayers();` | `()Ljava/util/ArrayList;` |
| 524 | `public static zombie.characters.IsoPlayer getPlayerFromUsername(java.lang.String);` | `(Ljava/lang/String;)Lzombie/characters/IsoPlayer;` |
| 525 | `public static boolean isCoopHost();` | `()Z` |
| 526 | `public static void setAdmin();` | `()V` |
| 527 | `public static void addWarningPoint(java.lang.String, java.lang.String, int);` | `(Ljava/lang/String;Ljava/lang/String;I)V` |
| 528 | `public static void disconnect();` | `()V` |
| 529 | `public static void writeLog(java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;)V` |
| 530 | `public static void doKeyPress(boolean);` | `(Z)V` |
| 531 | `public static java.util.Stack<zombie.scripting.objects.EvolvedRecipe> getEvolvedRecipes();` | `()Ljava/util/Stack;` |
| 532 | `public static zombie.iso.zones.Zone getZone(int, int, int);` | `(III)Lzombie/iso/zones/Zone;` |
| 533 | `public static java.util.ArrayList<zombie.iso.zones.Zone> getZones(int, int, int);` | `(III)Ljava/util/ArrayList;` |
| 534 | `public static zombie.iso.zones.VehicleZone getVehicleZoneAt(int, int, int);` | `(III)Lzombie/iso/zones/VehicleZone;` |
| 535 | `public static int getCellMinX();` | `()I` |
| 536 | `public static int getCellMaxX();` | `()I` |
| 537 | `public static int getCellMinY();` | `()I` |
| 538 | `public static int getCellMaxY();` | `()I` |
| 539 | `public static java.lang.String replaceWith(java.lang.String, java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;` |
| 540 | `public static long getTimestamp();` | `()J` |
| 541 | `public static long getTimestampMs();` | `()J` |
| 542 | `public static void forceSnowCheck();` | `()V` |
| 543 | `public static long getGametimeTimestamp();` | `()J` |
| 544 | `public static boolean canInviteFriends();` | `()Z` |
| 545 | `public static void inviteFriend(java.lang.String);` | `(Ljava/lang/String;)V` |
| 546 | `public static se.krka.kahlua.vm.KahluaTable getFriendsList();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 547 | `public static java.lang.Boolean getSteamModeActive();` | `()Ljava/lang/Boolean;` |
| 548 | `public static java.lang.Boolean getStreamModeActive();` | `()Ljava/lang/Boolean;` |
| 549 | `public static java.lang.Boolean getRemotePlayModeActive();` | `()Ljava/lang/Boolean;` |
| 550 | `public static boolean isValidSteamID(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 551 | `public static java.lang.String getCurrentUserSteamID();` | `()Ljava/lang/String;` |
| 552 | `public static java.lang.String getCurrentUserProfileName();` | `()Ljava/lang/String;` |
| 553 | `public static boolean getSteamScoreboard();` | `()Z` |
| 554 | `public static boolean isSteamOverlayEnabled();` | `()Z` |
| 555 | `public static void activateSteamOverlayToWorkshop();` | `()V` |
| 556 | `public static void activateSteamOverlayToWorkshopUser();` | `()V` |
| 557 | `public static void activateSteamOverlayToWorkshopItem(java.lang.String);` | `(Ljava/lang/String;)V` |
| 558 | `public static void activateSteamOverlayToWebPage(java.lang.String);` | `(Ljava/lang/String;)V` |
| 559 | `public static java.lang.String getSteamProfileNameFromSteamID(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 560 | `public static zombie.core.textures.Texture getSteamAvatarFromSteamID(java.lang.String);` | `(Ljava/lang/String;)Lzombie/core/textures/Texture;` |
| 561 | `public static java.lang.String getSteamIDFromUsername(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 562 | `public static void resetRegionFile();` | `()V` |
| 563 | `public static java.lang.String getSteamProfileNameFromUsername(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 564 | `public static zombie.core.textures.Texture getSteamAvatarFromUsername(java.lang.String);` | `(Ljava/lang/String;)Lzombie/core/textures/Texture;` |
| 565 | `public static java.util.ArrayList<zombie.core.znet.SteamWorkshopItem> getSteamWorkshopStagedItems();` | `()Ljava/util/ArrayList;` |
| 566 | `public static java.util.ArrayList<java.lang.String> getSteamWorkshopItemIDs();` | `()Ljava/util/ArrayList;` |
| 567 | `public static java.util.ArrayList<zombie.gameStates.ChooseGameInfo$Mod> getSteamWorkshopItemMods(java.lang.String);` | `(Ljava/lang/String;)Ljava/util/ArrayList;` |
| 568 | `public static boolean isSteamRunningOnSteamDeck();` | `()Z` |
| 569 | `public static boolean showSteamGamepadTextInput(boolean, boolean, java.lang.String, int, java.lang.String);` | `(ZZLjava/lang/String;ILjava/lang/String;)Z` |
| 570 | `public static boolean showSteamFloatingGamepadTextInput(boolean, int, int, int, int);` | `(ZIIII)Z` |
| 571 | `public static boolean isFloatingGamepadTextInputVisible();` | `()Z` |
| 572 | `public static void sendPlayerStatsChange(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 573 | `public static void sendPersonalColor(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 574 | `public static void requestTrading(zombie.characters.IsoPlayer, zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;Lzombie/characters/IsoPlayer;)V` |
| 575 | `public static void acceptTrading(zombie.characters.IsoPlayer, zombie.characters.IsoPlayer, boolean);` | `(Lzombie/characters/IsoPlayer;Lzombie/characters/IsoPlayer;Z)V` |
| 576 | `public static void requestMedicalCheck(zombie.characters.IsoPlayer, zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;Lzombie/characters/IsoPlayer;)V` |
| 577 | `public static void acceptMedicalCheck(zombie.characters.IsoPlayer, zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;Lzombie/characters/IsoPlayer;)V` |
| 578 | `public static void tradingUISendAddItem(zombie.characters.IsoPlayer, zombie.characters.IsoPlayer, zombie.inventory.InventoryItem);` | `(Lzombie/characters/IsoPlayer;Lzombie/characters/IsoPlayer;Lzombie/inventory/InventoryItem;)V` |
| 579 | `public static void tradingUISendRemoveItem(zombie.characters.IsoPlayer, zombie.characters.IsoPlayer, zombie.inventory.InventoryItem);` | `(Lzombie/characters/IsoPlayer;Lzombie/characters/IsoPlayer;Lzombie/inventory/InventoryItem;)V` |
| 580 | `public static void tradingUISendUpdateState(zombie.characters.IsoPlayer, zombie.characters.IsoPlayer, zombie.core.TradingState);` | `(Lzombie/characters/IsoPlayer;Lzombie/characters/IsoPlayer;Lzombie/core/TradingState;)V` |
| 581 | `public static void sendWarManagerUpdate(int, java.lang.String, zombie.network.WarManager$State);` | `(ILjava/lang/String;Lzombie/network/WarManager$State;)V` |
| 582 | `public static java.lang.String getTwoLetters(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 583 | `private static boolean isPunctuation(char);` | `(C)Z` |
| 584 | `private static int findBestSplitPoint(java.lang.String, int);` | `(Ljava/lang/String;I)I` |
| 585 | `public static se.krka.kahlua.vm.KahluaTable splitString(java.lang.String, int);` | `(Ljava/lang/String;I)Lse/krka/kahlua/vm/KahluaTable;` |
| 586 | `public static void querySteamWorkshopItemDetails(java.util.ArrayList<java.lang.String>, se.krka.kahlua.vm.LuaClosure, java.lang.Object);` | `(Ljava/util/ArrayList;Lse/krka/kahlua/vm/LuaClosure;Ljava/lang/Object;)V` |
| 587 | `public static void connectToServerStateCallback(java.lang.String);` | `(Ljava/lang/String;)V` |
| 588 | `public static se.krka.kahlua.vm.KahluaTable getPublicServersList();` | `()Lse/krka/kahlua/vm/KahluaTable;` |
| 589 | `public static void steamRequestInternetServersList();` | `()V` |
| 590 | `public static void steamReleaseInternetServersRequest();` | `()V` |
| 591 | `public static int steamRequestInternetServersCount();` | `()I` |
| 592 | `public static zombie.network.Server steamGetInternetServerDetails(int);` | `(I)Lzombie/network/Server;` |
| 593 | `public static boolean steamRequestServerRules(java.lang.String, int);` | `(Ljava/lang/String;I)Z` |
| 594 | `public static java.lang.String getHostByName(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 595 | `public static boolean steamRequestServerDetails(java.lang.String, int);` | `(Ljava/lang/String;I)Z` |
| 596 | `public static boolean isPublicServerListAllowed();` | `()Z` |
| 597 | `public static boolean isSteamServerBrowserEnabled();` | `()Z` |
| 598 | `public static void testSound();` | `()V` |
| 599 | `public static java.util.ArrayList<java.lang.String> getFMODEventPathList();` | `()Ljava/util/ArrayList;` |
| 600 | `public static void debugSetRoomType(java.lang.Double);` | `(Ljava/lang/Double;)V` |
| 601 | `public static se.krka.kahlua.vm.KahluaTable copyTable(se.krka.kahlua.vm.KahluaTable);` | `(Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaTable;` |
| 602 | `public static se.krka.kahlua.vm.KahluaTable mergeTable(se.krka.kahlua.vm.KahluaTable...);` | `([Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaTable;` |
| 603 | `public static se.krka.kahlua.vm.KahluaTable copyTable(se.krka.kahlua.vm.KahluaTable, se.krka.kahlua.vm.KahluaTable);` | `(Lse/krka/kahlua/vm/KahluaTable;Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaTable;` |
| 604 | `public static void renderIsoCircle(float, float, float, float, int, int, float, float, float, float);` | `(FFFFIIFFFF)V` |
| 605 | `public static void renderIsoRect(float, float, float, float, float, float, float, float, int);` | `(FFFFFFFFI)V` |
| 606 | `public static void renderLine(float, float, float, float, float, float, float, float, float, float);` | `(FFFFFFFFFF)V` |
| 607 | `public static void renderIsoLine(float, float, float, float, float, float, int, float, float, float, float);` | `(FFFFFFIFFFF)V` |
| 608 | `public static void configureLighting(float);` | `(F)V` |
| 609 | `public static void invalidateLighting();` | `()V` |
| 610 | `public static void testHelicopter();` | `()V` |
| 611 | `public static void endHelicopter();` | `()V` |
| 612 | `public static zombie.network.ServerSettingsManager getServerSettingsManager();` | `()Lzombie/network/ServerSettingsManager;` |
| 613 | `public static void rainConfig(java.lang.String, int);` | `(Ljava/lang/String;I)V` |
| 614 | `public static void sendSwitchSeat(zombie.vehicles.BaseVehicle, zombie.characters.IsoGameCharacter, int, int);` | `(Lzombie/vehicles/BaseVehicle;Lzombie/characters/IsoGameCharacter;II)V` |
| 615 | `public static zombie.vehicles.BaseVehicle getVehicleById(int);` | `(I)Lzombie/vehicles/BaseVehicle;` |
| 616 | `public static void removeVehicle(zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle);` | `(Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;)V` |
| 617 | `public static void removeAllVehicles(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 618 | `public void addBloodSplat(zombie.iso.IsoGridSquare, int);` | `(Lzombie/iso/IsoGridSquare;I)V` |
| 619 | `public void addBloodSplat(zombie.iso.IsoGridSquare, int, float, float);` | `(Lzombie/iso/IsoGridSquare;IFF)V` |
| 620 | `public static void addCarCrash();` | `()V` |
| 621 | `public static zombie.iso.objects.IsoDeadBody createRandomDeadBody(zombie.iso.IsoGridSquare, int);` | `(Lzombie/iso/IsoGridSquare;I)Lzombie/iso/objects/IsoDeadBody;` |
| 622 | `public void addZombieSitting(int, int, int);` | `(III)V` |
| 623 | `public void addZombiesEating(int, int, int, int, boolean);` | `(IIIIZ)V` |
| 624 | `public java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInOutfitArea(int, int, int, int, int, int, java.lang.String, java.lang.Integer);` | `(IIIIIILjava/lang/String;Ljava/lang/Integer;)Ljava/util/ArrayList;` |
| 625 | `public static java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInOutfit(int, int, int, int, java.lang.String, java.lang.Integer);` | `(IIIILjava/lang/String;Ljava/lang/Integer;)Ljava/util/ArrayList;` |
| 626 | `public static java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInOutfit(int, int, int, int, java.lang.String, java.lang.Integer, boolean, boolean, boolean, boolean, boolean, boolean, float);` | `(IIIILjava/lang/String;Ljava/lang/Integer;ZZZZZZF)Ljava/util/ArrayList;` |
| 627 | `public static java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInOutfit(int, int, int, int, java.lang.String, java.lang.Integer, boolean, boolean, boolean, boolean, boolean, boolean, float, boolean);` | `(IIIILjava/lang/String;Ljava/lang/Integer;ZZZZZZFZ)Ljava/util/ArrayList;` |
| 628 | `public static java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInOutfit(int, int, int, int, java.lang.String, java.lang.Integer, boolean, boolean, boolean, boolean, boolean, boolean, float, boolean, float);` | `(IIIILjava/lang/String;Ljava/lang/Integer;ZZZZZZFZF)Ljava/util/ArrayList;` |
| 629 | `public static java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInOutfit(int, int, int, int, java.lang.String, java.lang.Integer, boolean, boolean, boolean, boolean, boolean, boolean, float, boolean, float, boolean);` | `(IIIILjava/lang/String;Ljava/lang/Integer;ZZZZZZFZFZ)Ljava/util/ArrayList;` |
| 630 | `public static java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInOutfit(int, int, int, int, java.lang.String, java.lang.Integer, boolean, boolean, boolean, boolean, boolean, boolean, float, boolean, float, boolean, boolean);` | `(IIIILjava/lang/String;Ljava/lang/Integer;ZZZZZZFZFZZ)Ljava/util/ArrayList;` |
| 631 | `public java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInBuilding(zombie.iso.BuildingDef, int, java.lang.String, zombie.iso.RoomDef, java.lang.Integer);` | `(Lzombie/iso/BuildingDef;ILjava/lang/String;Lzombie/iso/RoomDef;Ljava/lang/Integer;)Ljava/util/ArrayList;` |
| 632 | `public static zombie.vehicles.BaseVehicle addVehicleDebug(java.lang.String, zombie.iso.IsoDirections, java.lang.Integer, zombie.iso.IsoGridSquare);` | `(Ljava/lang/String;Lzombie/iso/IsoDirections;Ljava/lang/Integer;Lzombie/iso/IsoGridSquare;)Lzombie/vehicles/BaseVehicle;` |
| 633 | `public static zombie.vehicles.BaseVehicle addVehicle(java.lang.String, int, int, int);` | `(Ljava/lang/String;III)Lzombie/vehicles/BaseVehicle;` |
| 634 | `public static void attachTrailerToPlayerVehicle(int);` | `(I)V` |
| 635 | `public static java.lang.String getKeyName(int);` | `(I)Ljava/lang/String;` |
| 636 | `public static int getKeyCode(java.lang.String);` | `(Ljava/lang/String;)I` |
| 637 | `public static void queueCharEvent(java.lang.String);` | `(Ljava/lang/String;)V` |
| 638 | `public static void queueKeyEvent(int);` | `(I)V` |
| 639 | `public static void addAllVehicles();` | `()V` |
| 640 | `public static void addAllBurntVehicles();` | `()V` |
| 641 | `public static void addAllSmashedVehicles();` | `()V` |
| 642 | `public static void addAllVehicles(java.util.function.Predicate<zombie.scripting.objects.VehicleScript>);` | `(Ljava/util/function/Predicate;)V` |
| 643 | `public static zombie.vehicles.BaseVehicle addPhysicsObject();` | `()Lzombie/vehicles/BaseVehicle;` |
| 644 | `public static void toggleVehicleRenderToTexture();` | `()V` |
| 645 | `public static void reloadSoundFiles();` | `()V` |
| 646 | `public static zombie.gameStates.AnimationViewerState getAnimationViewerState();` | `()Lzombie/gameStates/AnimationViewerState;` |
| 647 | `public static zombie.gameStates.AttachmentEditorState getAttachmentEditorState();` | `()Lzombie/gameStates/AttachmentEditorState;` |
| 648 | `public static zombie.vehicles.EditVehicleState getEditVehicleState();` | `()Lzombie/vehicles/EditVehicleState;` |
| 649 | `public static zombie.gameStates.SpriteModelEditorState getSpriteModelEditorState();` | `()Lzombie/gameStates/SpriteModelEditorState;` |
| 650 | `public static void showAnimationViewer();` | `()V` |
| 651 | `public static void showAttachmentEditor();` | `()V` |
| 652 | `public static void showChunkDebugger();` | `()V` |
| 653 | `public static zombie.gameStates.TileGeometryState getTileGeometryState();` | `()Lzombie/gameStates/TileGeometryState;` |
| 654 | `public static void showGlobalObjectDebugger();` | `()V` |
| 655 | `public static void showSeamEditor();` | `()V` |
| 656 | `public static zombie.gameStates.SeamEditorState getSeamEditorState();` | `()Lzombie/gameStates/SeamEditorState;` |
| 657 | `public static void showSpriteModelEditor();` | `()V` |
| 658 | `public static void showVehicleEditor(java.lang.String);` | `(Ljava/lang/String;)V` |
| 659 | `public static void showWorldMapEditor(java.lang.String);` | `(Ljava/lang/String;)V` |
| 660 | `public static void reloadVehicles();` | `()V` |
| 661 | `public static void reloadEngineRPM();` | `()V` |
| 662 | `public static void reloadXui();` | `()V` |
| 663 | `public static void reloadScripts(zombie.scripting.ScriptType);` | `(Lzombie/scripting/ScriptType;)V` |
| 664 | `public static void reloadEntityScripts();` | `()V` |
| 665 | `public static void reloadEntitiesDebug();` | `()V` |
| 666 | `public static void reloadEntityDebug(zombie.entity.GameEntity);` | `(Lzombie/entity/GameEntity;)V` |
| 667 | `public static void reloadEntityFromScriptDebug(zombie.entity.GameEntity);` | `(Lzombie/entity/GameEntity;)V` |
| 668 | `public static java.util.ArrayList<zombie.entity.GameEntity> getIsoEntitiesDebug();` | `()Ljava/util/ArrayList;` |
| 669 | `public static java.lang.String proceedPM(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 670 | `public static void processSayMessage(java.lang.String);` | `(Ljava/lang/String;)V` |
| 671 | `public static void processGeneralMessage(java.lang.String);` | `(Ljava/lang/String;)V` |
| 672 | `public static void processShoutMessage(java.lang.String);` | `(Ljava/lang/String;)V` |
| 673 | `public static void ProceedFactionMessage(java.lang.String);` | `(Ljava/lang/String;)V` |
| 674 | `public static void ProcessSafehouseMessage(java.lang.String);` | `(Ljava/lang/String;)V` |
| 675 | `public static void ProcessAdminChatMessage(java.lang.String);` | `(Ljava/lang/String;)V` |
| 676 | `public static void showWrongChatTabMessage(int, int, java.lang.String);` | `(IILjava/lang/String;)V` |
| 677 | `public static void focusOnTab(java.lang.Short);` | `(Ljava/lang/Short;)V` |
| 678 | `public static void updateChatSettings(java.lang.String, boolean, boolean);` | `(Ljava/lang/String;ZZ)V` |
| 679 | `public static java.lang.Boolean checkPlayerCanUseChat(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/Boolean;` |
| 680 | `public static void reloadVehicleTextures(java.lang.String);` | `(Ljava/lang/String;)V` |
| 681 | `public static void useStaticErosionRand(boolean);` | `(Z)V` |
| 682 | `public static zombie.iso.weather.ClimateManager getClimateManager();` | `()Lzombie/iso/weather/ClimateManager;` |
| 683 | `public static zombie.iso.weather.ClimateMoon getClimateMoon();` | `()Lzombie/iso/weather/ClimateMoon;` |
| 684 | `public static zombie.iso.WorldMarkers getWorldMarkers();` | `()Lzombie/iso/WorldMarkers;` |
| 685 | `public static zombie.iso.IsoMarkers getIsoMarkers();` | `()Lzombie/iso/IsoMarkers;` |
| 686 | `public static zombie.erosion.ErosionMain getErosion();` | `()Lzombie/erosion/ErosionMain;` |
| 687 | `public static java.util.ArrayList<java.lang.String> getAllOutfits(boolean);` | `(Z)Ljava/util/ArrayList;` |
| 688 | `public static java.util.ArrayList<java.lang.String> getAllVehicles();` | `()Ljava/util/ArrayList;` |
| 689 | `public static java.util.ArrayList<java.lang.String> getAllHairStyles(boolean);` | `(Z)Ljava/util/ArrayList;` |
| 690 | `public static zombie.core.skinnedmodel.population.HairStyles getHairStylesInstance();` | `()Lzombie/core/skinnedmodel/population/HairStyles;` |
| 691 | `public static zombie.core.skinnedmodel.population.BeardStyles getBeardStylesInstance();` | `()Lzombie/core/skinnedmodel/population/BeardStyles;` |
| 692 | `public static java.util.ArrayList<java.lang.String> getAllBeardStyles();` | `()Ljava/util/ArrayList;` |
| 693 | `public static zombie.core.skinnedmodel.population.VoiceStyles getVoiceStylesInstance();` | `()Lzombie/core/skinnedmodel/population/VoiceStyles;` |
| 694 | `public static java.util.ArrayList<zombie.core.skinnedmodel.population.VoiceStyle> getAllVoiceStyles();` | `()Ljava/util/ArrayList;` |
| 695 | `public static se.krka.kahlua.vm.KahluaTable getAllItemsForBodyLocation(java.lang.String);` | `(Ljava/lang/String;)Lse/krka/kahlua/vm/KahluaTable;` |
| 696 | `public static java.util.ArrayList<java.lang.String> getAllDecalNamesForItem(zombie.inventory.InventoryItem);` | `(Lzombie/inventory/InventoryItem;)Ljava/util/ArrayList;` |
| 697 | `public void screenZoomIn();` | `()V` |
| 698 | `public void screenZoomOut();` | `()V` |
| 699 | `public void addSound(zombie.iso.IsoObject, int, int, int, int, int);` | `(Lzombie/iso/IsoObject;IIIII)V` |
| 700 | `public void sendPlaySound(java.lang.String, boolean, zombie.iso.IsoMovingObject);` | `(Ljava/lang/String;ZLzombie/iso/IsoMovingObject;)V` |
| 701 | `public void sendIconFound(zombie.characters.IsoPlayer, java.lang.String, float);` | `(Lzombie/characters/IsoPlayer;Ljava/lang/String;F)V` |
| 702 | `public void sendForageRequestZone(zombie.characters.IsoPlayer, java.lang.String);` | `(Lzombie/characters/IsoPlayer;Ljava/lang/String;)V` |
| 703 | `public void sendForagePool(zombie.characters.IsoPlayer, java.lang.String, se.krka.kahlua.vm.KahluaTable);` | `(Lzombie/characters/IsoPlayer;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)V` |
| 704 | `public void sendForageSpot(zombie.characters.IsoPlayer, java.lang.String);` | `(Lzombie/characters/IsoPlayer;Ljava/lang/String;)V` |
| 705 | `public int getLoosingXpValue();` | `()I` |
| 706 | `public int getLoosingXpTick(java.lang.Object);` | `(Ljava/lang/Object;)I` |
| 707 | `public void addXpNoMultiplier(zombie.characters.IsoPlayer, zombie.characters.skills.PerkFactory$Perk, float);` | `(Lzombie/characters/IsoPlayer;Lzombie/characters/skills/PerkFactory$Perk;F)V` |
| 708 | `public void addXp(zombie.characters.IsoPlayer, zombie.characters.skills.PerkFactory$Perk, float);` | `(Lzombie/characters/IsoPlayer;Lzombie/characters/skills/PerkFactory$Perk;F)V` |
| 709 | `public void addXpMultiplier(zombie.characters.IsoPlayer, zombie.characters.skills.PerkFactory$Perk, float, int, int);` | `(Lzombie/characters/IsoPlayer;Lzombie/characters/skills/PerkFactory$Perk;FII)V` |
| 710 | `public void syncBodyPart(zombie.characters.BodyDamage.BodyPart, long);` | `(Lzombie/characters/BodyDamage/BodyPart;J)V` |
| 711 | `public void syncPlayerStats(zombie.characters.IsoPlayer, int);` | `(Lzombie/characters/IsoPlayer;I)V` |
| 712 | `public void sendPlayerStat(zombie.characters.IsoPlayer, zombie.characters.CharacterStat);` | `(Lzombie/characters/IsoPlayer;Lzombie/characters/CharacterStat;)V` |
| 713 | `public void sendPlayerNutrition(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 714 | `public void SyncXp(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 715 | `public java.lang.String checkServerName(java.lang.String);` | `(Ljava/lang/String;)Ljava/lang/String;` |
| 716 | `public void Render3DItem(zombie.inventory.InventoryItem, zombie.iso.IsoGridSquare, float, float, float, float);` | `(Lzombie/inventory/InventoryItem;Lzombie/iso/IsoGridSquare;FFFF)V` |
| 717 | `public zombie.iso.ContainerOverlays getContainerOverlays();` | `()Lzombie/iso/ContainerOverlays;` |
| 718 | `public zombie.iso.TileOverlays getTileOverlays();` | `()Lzombie/iso/TileOverlays;` |
| 719 | `public void NewMapBinaryFile(java.lang.String) throws java.io.IOException;` | `(Ljava/lang/String;)V` |
| 720 | `public java.lang.Double getAverageFSP();` | `()Ljava/lang/Double;` |
| 721 | `public long getCPUTime();` | `()J` |
| 722 | `public long getGPUTime();` | `()J` |
| 723 | `public long getCPUWait();` | `()J` |
| 724 | `public long getGPUWait();` | `()J` |
| 725 | `public int getServerFPS();` | `()I` |
| 726 | `public static byte createItemTransaction(zombie.characters.IsoPlayer, se.krka.kahlua.j2se.KahluaTableImpl, zombie.inventory.ItemContainer, zombie.inventory.ItemContainer);` | `(Lzombie/characters/IsoPlayer;Lse/krka/kahlua/j2se/KahluaTableImpl;Lzombie/inventory/ItemContainer;Lzombie/inventory/ItemContainer;)B` |
| 727 | `private static java.util.List<zombie.inventory.InventoryItem> extractItems(se.krka.kahlua.j2se.KahluaTableImpl);` | `(Lse/krka/kahlua/j2se/KahluaTableImpl;)Ljava/util/List;` |
| 728 | `public static void removeItemTransaction(byte, boolean);` | `(BZ)V` |
| 729 | `public static boolean isItemTransactionConsistent(zombie.inventory.InventoryItem, zombie.inventory.ItemContainer, zombie.inventory.ItemContainer, java.lang.String, zombie.characters.IsoPlayer);` | `(Lzombie/inventory/InventoryItem;Lzombie/inventory/ItemContainer;Lzombie/inventory/ItemContainer;Ljava/lang/String;Lzombie/characters/IsoPlayer;)Z` |
| 730 | `public static boolean isItemTransactionDone(byte);` | `(B)Z` |
| 731 | `public static boolean isItemTransactionRejected(byte);` | `(B)Z` |
| 732 | `public static int getItemTransactionDuration(byte);` | `(B)I` |
| 733 | `public static boolean isActionDone(zombie.characters.IsoPlayer, byte);` | `(Lzombie/characters/IsoPlayer;B)Z` |
| 734 | `public static boolean isActionRejected(zombie.characters.IsoPlayer, byte);` | `(Lzombie/characters/IsoPlayer;B)Z` |
| 735 | `public static int getActionDuration(zombie.characters.IsoPlayer, byte);` | `(Lzombie/characters/IsoPlayer;B)I` |
| 736 | `public static void removeAction(zombie.characters.IsoPlayer, byte, boolean);` | `(Lzombie/characters/IsoPlayer;BZ)V` |
| 737 | `public static void emulateAnimEvent(zombie.core.NetTimedAction, long, java.lang.String, java.lang.String);` | `(Lzombie/core/NetTimedAction;JLjava/lang/String;Ljava/lang/String;)V` |
| 738 | `public static void emulateAnimEventOnce(zombie.core.NetTimedAction, long, java.lang.String, java.lang.String);` | `(Lzombie/core/NetTimedAction;JLjava/lang/String;Ljava/lang/String;)V` |
| 739 | `public static boolean detectBadWords(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 740 | `public static int getMinUsernameLength();` | `()I` |
| 741 | `public static int getMaxUsernameLength();` | `()I` |
| 742 | `public static boolean profanityFilterCheck(java.lang.String);` | `(Ljava/lang/String;)Z` |
| 743 | `public static void showDebugInfoInChat(java.lang.String);` | `(Ljava/lang/String;)V` |
| 744 | `public static byte createBuildAction(zombie.characters.IsoPlayer, float, float, float, boolean, java.lang.String, se.krka.kahlua.vm.KahluaTable);` | `(Lzombie/characters/IsoPlayer;FFFZLjava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)B` |
| 745 | `public static byte startFishingAction(zombie.characters.IsoPlayer, zombie.inventory.InventoryItem, zombie.iso.IsoGridSquare, se.krka.kahlua.vm.KahluaTable);` | `(Lzombie/characters/IsoPlayer;Lzombie/inventory/InventoryItem;Lzombie/iso/IsoGridSquare;Lse/krka/kahlua/vm/KahluaTable;)B` |
| 746 | `public static void syncItemActivated(zombie.characters.IsoPlayer, zombie.inventory.InventoryItem);` | `(Lzombie/characters/IsoPlayer;Lzombie/inventory/InventoryItem;)V` |
| 747 | `public void syncItemModData(zombie.characters.IsoPlayer, zombie.inventory.InventoryItem);` | `(Lzombie/characters/IsoPlayer;Lzombie/inventory/InventoryItem;)V` |
| 748 | `public void syncItemFields(zombie.characters.IsoPlayer, zombie.inventory.InventoryItem);` | `(Lzombie/characters/IsoPlayer;Lzombie/inventory/InventoryItem;)V` |
| 749 | `public void syncHandWeaponFields(zombie.characters.IsoPlayer, zombie.inventory.types.HandWeapon);` | `(Lzombie/characters/IsoPlayer;Lzombie/inventory/types/HandWeapon;)V` |
| 750 | `public zombie.inventory.InventoryItem getPickedUpFish(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)Lzombie/inventory/InventoryItem;` |
| 751 | `public static void sendAddItemToContainer(zombie.inventory.ItemContainer, zombie.inventory.InventoryItem);` | `(Lzombie/inventory/ItemContainer;Lzombie/inventory/InventoryItem;)V` |
| 752 | `public static void sendAddObjectToMap(zombie.iso.IsoGridSquare, java.lang.String);` | `(Lzombie/iso/IsoGridSquare;Ljava/lang/String;)V` |
| 753 | `public static void sendAddItemsToContainer(zombie.inventory.ItemContainer, java.util.ArrayList<zombie.inventory.InventoryItem>);` | `(Lzombie/inventory/ItemContainer;Ljava/util/ArrayList;)V` |
| 754 | `public static void sendAttachedItem(zombie.characters.IsoGameCharacter, java.lang.String, zombie.inventory.InventoryItem);` | `(Lzombie/characters/IsoGameCharacter;Ljava/lang/String;Lzombie/inventory/InventoryItem;)V` |
| 755 | `public static void sendReplaceItemInContainer(zombie.inventory.ItemContainer, zombie.inventory.InventoryItem, zombie.inventory.InventoryItem);` | `(Lzombie/inventory/ItemContainer;Lzombie/inventory/InventoryItem;Lzombie/inventory/InventoryItem;)V` |
| 756 | `public static void sendRemoveItemFromContainer(zombie.inventory.ItemContainer, zombie.inventory.InventoryItem);` | `(Lzombie/inventory/ItemContainer;Lzombie/inventory/InventoryItem;)V` |
| 757 | `public static void sendRemoveItemsFromContainer(zombie.inventory.ItemContainer, java.util.ArrayList<zombie.inventory.InventoryItem>);` | `(Lzombie/inventory/ItemContainer;Ljava/util/ArrayList;)V` |
| 758 | `public static void replaceItemInContainer(zombie.inventory.ItemContainer, zombie.inventory.InventoryItem, zombie.inventory.InventoryItem);` | `(Lzombie/inventory/ItemContainer;Lzombie/inventory/InventoryItem;Lzombie/inventory/InventoryItem;)V` |
| 759 | `public static void log(zombie.debug.DebugType, java.lang.String);` | `(Lzombie/debug/DebugType;Ljava/lang/String;)V` |
| 760 | `public static void teleportPlayers(zombie.characters.IsoPlayer);` | `(Lzombie/characters/IsoPlayer;)V` |
| 761 | `public static void checkModsNeedUpdate(zombie.core.raknet.UdpConnection);` | `(Lzombie/core/raknet/UdpConnection;)V` |
| 762 | `public static zombie.iso.SearchMode getSearchMode();` | `()Lzombie/iso/SearchMode;` |
| 763 | `public static void transmitBigWaterSplash(int, int, float, float);` | `(IIFF)V` |
| 764 | `public static void addAreaHighlight(int, int, int, int, int, float, float, float, float);` | `(IIIIIFFFF)V` |
| 765 | `public static void addAreaHighlightForPlayer(int, int, int, int, int, int, float, float, float, float);` | `(IIIIIIFFFF)V` |
| 766 | `public static void configRoomFade(float, float);` | `(FF)V` |
| 767 | `public static void timSort(se.krka.kahlua.vm.KahluaTable, java.lang.Object);` | `(Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)V` |
| 768 | `public static java.lang.Object javaListRemoveAt(java.util.List<?>, int);` | `(Ljava/util/List;I)Ljava/lang/Object;` |
| 769 | `public static void sendDebugStory(zombie.iso.IsoGridSquare, int, java.lang.String);` | `(Lzombie/iso/IsoGridSquare;ILjava/lang/String;)V` |
| 770 | `public static void displayLUATable(se.krka.kahlua.vm.KahluaTable);` | `(Lse/krka/kahlua/vm/KahluaTable;)V` |
| 771 | `public static void showTimers(java.lang.String);` | `(Ljava/lang/String;)V` |
| 772 | `public static void showTimersTotal(java.lang.String);` | `(Ljava/lang/String;)V` |
| 773 | `public static void resetTimers(java.lang.String);` | `(Ljava/lang/String;)V` |
| 774 | `public static void getTimerKept(java.lang.String, java.lang.String);` | `(Ljava/lang/String;Ljava/lang/String;)V` |
| 775 | `public static java.util.List<zombie.characters.CheatType> getCheatTypes();` | `()Ljava/util/List;` |
| 776 | `public static java.util.List<zombie.worldMap.streets.WorldMapStreet> getStreets(zombie.worldMap.streets.WorldMapStreets);` | `(Lzombie/worldMap/streets/WorldMapStreets;)Ljava/util/List;` |
| 777 | `private static int lambda$getAllVoiceStyles$0(zombie.core.skinnedmodel.population.VoiceStyle, zombie.core.skinnedmodel.population.VoiceStyle);` | `(Lzombie/core/skinnedmodel/population/VoiceStyle;Lzombie/core/skinnedmodel/population/VoiceStyle;)I` |
| 778 | `private static int lambda$getAllBeardStyles$0(zombie.core.skinnedmodel.population.BeardStyle, zombie.core.skinnedmodel.population.BeardStyle);` | `(Lzombie/core/skinnedmodel/population/BeardStyle;Lzombie/core/skinnedmodel/population/BeardStyle;)I` |
| 779 | `private static int lambda$getAllHairStyles$0(zombie.core.skinnedmodel.population.HairStyle, zombie.core.skinnedmodel.population.HairStyle);` | `(Lzombie/core/skinnedmodel/population/HairStyle;Lzombie/core/skinnedmodel/population/HairStyle;)I` |
| 780 | `private static boolean lambda$addAllSmashedVehicles$0(zombie.scripting.objects.VehicleScript);` | `(Lzombie/scripting/objects/VehicleScript;)Z` |
| 781 | `private static boolean lambda$addAllBurntVehicles$0(zombie.scripting.objects.VehicleScript);` | `(Lzombie/scripting/objects/VehicleScript;)Z` |
| 782 | `private static boolean lambda$addAllVehicles$0(zombie.scripting.objects.VehicleScript);` | `(Lzombie/scripting/objects/VehicleScript;)Z` |
| 783 | `private static void lambda$queueKeyEvent$0(int);` | `(I)V` |
| 784 | `private static void lambda$queueCharEvent$0(java.lang.String);` | `(Ljava/lang/String;)V` |
| 785 | `private static boolean lambda$deleteSavefileFilesMatchingInSubdirectories$1(java.nio.file.Path) throws java.io.IOException;` | `(Ljava/nio/file/Path;)Z` |
| 786 | `private static boolean lambda$deleteSavefileFilesMatchingInSubdirectories$0(java.lang.String, java.nio.file.Path) throws java.io.IOException;` | `(Ljava/lang/String;Ljava/nio/file/Path;)Z` |
| 787 | `private static boolean lambda$deleteSavefileFilesMatching$0(java.lang.String, java.nio.file.Path) throws java.io.IOException;` | `(Ljava/lang/String;Ljava/nio/file/Path;)Z` |
| 788 | `private static java.lang.String[] lambda$getSaveName$0(int);` | `(I)[Ljava/lang/String;` |

## 4. Exposer-exposed game classes (Lua-facing API)

LuaManager$Exposer exposes 971 classes to Lua via Kahlua's LuaJavaClassExposer.

Top package counts:

- `zombie/ai/MapKnowledge`: 1
- `zombie/ai/sadisticAIDirector/SleepingEvent`: 1
- `zombie/ai/states/AttackState`: 1
- `zombie/ai/states/BurntToDeath`: 1
- `zombie/ai/states/ClimbDownSheetRopeState`: 1
- `zombie/ai/states/ClimbOverFenceState`: 1
- `zombie/ai/states/ClimbOverWallState`: 1
- `zombie/ai/states/ClimbSheetRopeState`: 1
- `zombie/ai/states/ClimbThroughWindowState`: 1
- `zombie/ai/states/CloseWindowState`: 1
- `zombie/ai/states/CrawlingZombieTurnState`: 1
- `zombie/ai/states/FakeDeadAttackState`: 1
- `zombie/ai/states/FakeDeadZombieState`: 1
- `zombie/ai/states/FishingState`: 1
- `zombie/ai/states/FitnessState`: 1
- `zombie/ai/states/IdleState`: 1
- `zombie/ai/states/LungeState`: 1
- `zombie/ai/states/OpenWindowState`: 1
- `zombie/ai/states/PathFindState`: 1
- `zombie/ai/states/PlayerActionsState`: 1
- `zombie/ai/states/PlayerAimState`: 1
- `zombie/ai/states/PlayerEmoteState`: 1
- `zombie/ai/states/PlayerExtState`: 1
- `zombie/ai/states/PlayerFallDownState`: 1
- `zombie/ai/states/PlayerFallingState`: 1
- `zombie/ai/states/PlayerGetUpState`: 1
- `zombie/ai/states/PlayerHitReactionPVPState`: 1
- `zombie/ai/states/PlayerHitReactionState`: 1
- `zombie/ai/states/PlayerKnockedDown`: 1
- `zombie/ai/states/PlayerOnGroundState`: 1
- `zombie/ai/states/player/PlayerMilkAnimalState`: 1
- `zombie/ai/states/player/PlayerMovementState`: 1
- `zombie/ai/states/player/PlayerPetAnimalState`: 1
- `zombie/ai/states/player/PlayerShearAnimalState`: 1
- `zombie/ai/states/PlayerSitOnFurnitureState`: 1
- `zombie/ai/states/PlayerSitOnGroundState`: 1
- `zombie/ai/states/PlayerStrafeState`: 1
- `zombie/ai/states/SmashWindowState`: 1
- `zombie/ai/states/StaggerBackState`: 1
- `zombie/ai/states/SwipeStatePlayer`: 1

Full list: see Appendix D.

## 5. Kahlua interface & core class catalog

96 classes under `se/krka/kahlua` and `org/luaj/kahluafork`.

- `org/luaj/kahluafork`: 8 classes
- `se/krka/kahlua`: 88 classes

Full signatures: Appendix C.

### Key Kahlua interfaces consumed by LuaManager

- `se.krka.kahlua.vm.KahluaTable`
- `se.krka.kahlua.vm.KahluaThread`
- `se.krka.kahlua.vm.JavaFunction`
- `se.krka.kahlua.vm.Platform`
- `se.krka.kahlua.vm.Coroutine`
- `se.krka.kahlua.vm.LuaClosure`
- `se.krka.kahlua.converter.KahluaConverterManager`
- `se.krka.kahlua.integration.LuaCaller`
- `se.krka.kahlua.integration.expose.LuaJavaClassExposer`
- `se.krka.kahlua.j2se.J2SEPlatform`

## 6. Game consumers of Kahlua

305 classes in the game jar reference `se/krka/kahlua` (excluding Kahlua itself).

Package totals:

- `zombie.iso`: 54
- `zombie.network`: 43
- `zombie.Lua`: 26
- `zombie.characters`: 24
- `zombie.core`: 20
- `zombie.inventory`: 19
- `zombie.ui`: 19
- `zombie.scripting`: 11
- `zombie.vehicles`: 11
- `zombie.gameStates`: 9
- `zombie.globalObjects`: 9
- `zombie.worldMap`: 8
- `zombie.entity`: 6
- `zombie.randomizedWorld`: 5
- `zombie.text`: 5
- `zombie.ai`: 4
- `zombie.gizmo`: 3
- `zombie.pathfind`: 3
- `zombie.audio`: 2
- `zombie.popman`: 2
- `zombie.radio`: 2
- `zombie.spnetwork`: 2
- `zombie.world`: 2
- `zombie.basements`: 1
- `zombie.buildingRooms`: 1
- `zombie.debug`: 1
- `zombie.GameTime`: 1
- `zombie.GameWindow`: 1
- `zombie.input`: 1
- `zombie.SandboxOptions`: 1
- `zombie.SandboxOptions$BooleanSandboxOption`: 1
- `zombie.SandboxOptions$DoubleSandboxOption`: 1
- `zombie.SandboxOptions$EnumSandboxOption`: 1
- `zombie.SandboxOptions$IntegerSandboxOption`: 1
- `zombie.SandboxOptions$SandboxOption`: 1
- `zombie.SandboxOptions$StringSandboxOption`: 1
- `zombie.savefile`: 1
- `zombie.util`: 1
- `zombie.ZomboidGlobals`: 1

Full list: Appendix E.

## 7. Method descriptors & annotations

Kahlua integration uses method descriptors (Java method descriptor strings) and annotations:

- `se.krka.kahlua.integration.annotations.LuaMethod` — marks a method for exposure.
- `se.krka.kahlua.integration.annotations.LuaConstructor` — marks a constructor.
- `se.krka.kahlua.integration.annotations.Desc` — documentation text.
- `se.krka.kahlua.integration.expose.MethodDebugInformation` / `ClassDebugInformation` — store signature/parameter metadata.
- `se.krka.kahlua.integration.expose.DescriptorUtil` / `MethodParameterInformation` / `ClassParameterInformation` — descriptor parsing helpers.

Descriptor letter codes: `Z`=boolean, `B`=byte, `C`=char, `S`=short, `I`=int, `J`=long, `F`=float, `D`=double, `L<class>;`=object, `[`=array. Return void is `V`.

## 8. Replacement strategy (Kahlua -> LuaJIT)

| Layer | Current (Kahlua) | LuaJIT replacement |
|---|---|---|
| VM core | se.krka.kahlua.vm.* | Embed LuaJIT (native) via JNI/JNA/Panama; or Java-LuaJIT bridge (luajit-java) |
| Thread/coroutine | KahluaThread, Coroutine, LuaCallFrame | LuaJIT coroutine API + one main VM thread; adapt PZ threading model |
| Tables | KahluaTableImpl | LuaJIT table (TValue) via bridge; no direct Java table impl |
| Converters | KahluaConverterManager, JavaToLuaConverter/LuaToJavaConverter | Bridge type converters between Java objects and Lua userdata/lightuserdata |
| Exposure | LuaJavaClassExposer + @LuaMethod | Generate JNI bindings or annotation scanner producing glue; keep @LuaMethod metadata |
| Compiler | org.luaj.kahluafork.compiler (Lua source -> bytecode) OR se...LuaCompiler | LuaJIT builtin compiler (loadstring/loadfile); precompile to .luac? |
| Standard libs | BaseLib, StringLib, TableLib, MathLib, OsLib, CoroutineLib | LuaJIT standard libraries (mostly compatible) |
| Require/loadfile | se.krka.kahlua.require.* | LuaJIT `require`/`loadfile`/`dofile`; path handling by LuaManager.loadList |
| Profiler | se.krka.kahlua.profiler.* | Replace with LuaJIT profiler or custom JNI sampler |
| LuaManager state | static env/thread/caller/exposer | Hold LuaJIT `lua_State*` (pointer) + env table; migrate all statics |
| GlobalObject surface | ~788 exposed global functions | Re-expose through same names; values returned from Java |
| Exposed game classes | 971 classes | Regenerate exposure list; bridge methods dynamically |
| Game consumers | 305 classes reference Kahlua | Update imports/types to bridge abstractions (LuaTable interface) |
| Checksum/cache | initChecksum, loadedReturn | Recompute hashing of Lua files unaffected (concatenation) |

### Migration notes

- Keep a Java-side `LuaTable`/`LuaFunction` interface to minimize consumer changes.
- Kahlua `LuaCaller.call` maps to LuaJIT `pcall`; preserve error handling.
- Preserve LuaManager.loaded/loadedReturn semantics and `RunLua` behavior.
- Thread safety: Kahlua used VerifiedSingleKahluaThread/BlockingKahluaThread; LuaJIT states are not thread-safe across threads; serialize or per-thread states.
- Build 42 mod compatibility: keep global function names and table layouts identical.

---

# Appendices

## Appendix A — LuaManager javap

```text
Compiled from "LuaManager.java"
public final class zombie.Lua.LuaManager {
  private static final java.util.Set<java.lang.String> ALLOWED_FILE_EXTENSIONS;
    descriptor: Ljava/util/Set;
  public static se.krka.kahlua.converter.KahluaConverterManager converterManager;
    descriptor: Lse/krka/kahlua/converter/KahluaConverterManager;
  public static se.krka.kahlua.j2se.J2SEPlatform platform;
    descriptor: Lse/krka/kahlua/j2se/J2SEPlatform;
  public static se.krka.kahlua.vm.KahluaTable env;
    descriptor: Lse/krka/kahlua/vm/KahluaTable;
  public static se.krka.kahlua.vm.KahluaThread thread;
    descriptor: Lse/krka/kahlua/vm/KahluaThread;
  public static se.krka.kahlua.vm.KahluaThread debugthread;
    descriptor: Lse/krka/kahlua/vm/KahluaThread;
  public static se.krka.kahlua.integration.LuaCaller caller;
    descriptor: Lse/krka/kahlua/integration/LuaCaller;
  public static se.krka.kahlua.integration.LuaCaller debugcaller;
    descriptor: Lse/krka/kahlua/integration/LuaCaller;
  public static zombie.Lua.LuaManager$Exposer exposer;
    descriptor: Lzombie/Lua/LuaManager$Exposer;
  public static java.util.List<java.lang.String> loaded;
    descriptor: Ljava/util/List;
  private static final java.util.HashSet<java.lang.String> loading;
    descriptor: Ljava/util/HashSet;
  public static java.util.HashMap<java.lang.String, java.lang.Object> loadedReturn;
    descriptor: Ljava/util/HashMap;
  public static boolean checksumDone;
    descriptor: Z
  public static java.util.List<java.lang.String> loadList;
    descriptor: Ljava/util/List;
  private static final java.util.List<java.lang.String> paths;
    descriptor: Ljava/util/List;
  private static final java.util.Map<java.lang.String, se.krka.kahlua.vm.LuaClosure> filenameToClosure;
    descriptor: Ljava/util/Map;
  private static final java.util.HashMap<java.lang.String, java.lang.Object> luaFunctionMap;
    descriptor: Ljava/util/HashMap;
  private static final java.util.HashMap<java.lang.String, java.lang.Object> luaTableMap;
    descriptor: Ljava/util/HashMap;
  private static final java.util.HashMap<java.lang.String, zombie.core.textures.VideoTexture> videoTextures;
    descriptor: Ljava/util/HashMap;
  private static zombie.Lua.KahluaArrayConverter arrayConverter;
    descriptor: Lzombie/Lua/KahluaArrayConverter;
  private static final zombie.network.fields.character.PlayerID playerId;
    descriptor: Lzombie/network/fields/character/PlayerID;
  private static final java.util.HashSet<se.krka.kahlua.vm.KahluaTable> s_wiping;
    descriptor: Ljava/util/HashSet;
  public zombie.Lua.LuaManager();
    descriptor: ()V

  public static void outputTable(se.krka.kahlua.vm.KahluaTable, int);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;I)V

  private static void wipeRecurse(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V

  public static void init();
    descriptor: ()V

  public static void LoadDirBase(java.lang.String) throws java.lang.Exception;
    descriptor: (Ljava/lang/String;)V

  public static void LoadDirBase(java.lang.String, boolean) throws java.lang.Exception;
    descriptor: (Ljava/lang/String;Z)V

  public static void initChecksum() throws java.lang.Exception;
    descriptor: ()V

  public static void finishChecksum();
    descriptor: ()V

  public static void LoadDirBase() throws java.lang.Exception;
    descriptor: ()V

  public static void searchFolders(java.net.URI, java.io.File) throws java.io.IOException;
    descriptor: (Ljava/net/URI;Ljava/io/File;)V

  public static java.lang.String getLuaCacheDir();
    descriptor: ()Ljava/lang/String;

  public static java.lang.String getSandboxCacheDir();
    descriptor: ()Ljava/lang/String;

  public static boolean isIndieStoneUrl(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static void fillContainer(zombie.inventory.ItemContainer, zombie.characters.IsoPlayer);
    descriptor: (Lzombie/inventory/ItemContainer;Lzombie/characters/IsoPlayer;)V

  public static void updateOverlaySprite(zombie.iso.IsoObject);
    descriptor: (Lzombie/iso/IsoObject;)V

  public static se.krka.kahlua.vm.LuaClosure getDotDelimitedClosure(java.lang.String);
    descriptor: (Ljava/lang/String;)Lse/krka/kahlua/vm/LuaClosure;

  public static zombie.iso.IsoGridSquare AdjacentFreeTileFinder(zombie.iso.IsoGridSquare, zombie.characters.IsoPlayer);
    descriptor: (Lzombie/iso/IsoGridSquare;Lzombie/characters/IsoPlayer;)Lzombie/iso/IsoGridSquare;

  public static java.lang.Object RunLua(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/Object;

  public static java.lang.Object RunLua(java.lang.String, boolean);
    descriptor: (Ljava/lang/String;Z)Ljava/lang/Object;

  private static java.lang.Object RunLuaInternal(java.lang.String, boolean);
    descriptor: (Ljava/lang/String;Z)Ljava/lang/Object;

  public static java.lang.Object getFunctionObject(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/Object;

  public static java.lang.Object getFunctionObject(java.lang.String, zombie.debug.DebugType);
    descriptor: (Ljava/lang/String;Lzombie/debug/DebugType;)Ljava/lang/Object;

  public static java.lang.Object getTableObject(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/Object;

  public static java.lang.Object getTableObject(java.lang.String, zombie.debug.DebugType);
    descriptor: (Ljava/lang/String;Lzombie/debug/DebugType;)Ljava/lang/Object;

  public static java.lang.Object get(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/Object;

  public static void call(java.lang.String, java.lang.Object);
    descriptor: (Ljava/lang/String;Ljava/lang/Object;)V

  private static void exposeKeyboardKeys(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V

  private static void exposeMouseButtons(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V

  private static void exposeLuaCalendar();
    descriptor: ()V

  public static java.lang.String getHourMinuteJava();
    descriptor: ()Ljava/lang/String;

  public static void releaseAllVideoTextures();
    descriptor: ()V

  public static se.krka.kahlua.vm.KahluaTable copyTable(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaTable;

  public static se.krka.kahlua.vm.KahluaTable copyTable(se.krka.kahlua.vm.KahluaTable, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaTable;

  public static java.lang.StackTraceElement[] insertAnyLuaTraceElements(java.lang.StackTraceElement[]);
    descriptor: ([Ljava/lang/StackTraceElement;)[Ljava/lang/StackTraceElement;

  public static se.krka.kahlua.vm.LuaCallFrame[] getLuaStackTraceCallFrames(se.krka.kahlua.vm.Coroutine);
    descriptor: (Lse/krka/kahlua/vm/Coroutine;)[Lse/krka/kahlua/vm/LuaCallFrame;

  public static java.lang.String[] getLuaStackTraceStrings(se.krka.kahlua.vm.Coroutine);
    descriptor: (Lse/krka/kahlua/vm/Coroutine;)[Ljava/lang/String;

  public static java.lang.StackTraceElement[] getLuaStackStrace(se.krka.kahlua.vm.Coroutine);
    descriptor: (Lse/krka/kahlua/vm/Coroutine;)[Ljava/lang/StackTraceElement;

  private static void validateReflectionAccess(java.lang.Object);
    descriptor: (Ljava/lang/Object;)V

  static {};
    descriptor: ()V
}

```

## Appendix B — LuaManager$GlobalObject javap

```text
Compiled from "LuaManager.java"
public class zombie.Lua.LuaManager$GlobalObject {
  private static java.io.FileOutputStream outStream;
    descriptor: Ljava/io/FileOutputStream;
  private static java.io.FileInputStream inStream;
    descriptor: Ljava/io/FileInputStream;
  private static java.io.FileReader inFileReader;
    descriptor: Ljava/io/FileReader;
  private static java.io.BufferedReader inBufferedReader;
    descriptor: Ljava/io/BufferedReader;
  private static long timeLastRefresh;
    descriptor: J
  private static final zombie.Lua.LuaManager$GlobalObject$TimSortComparator timSortComparator;
    descriptor: Lzombie/Lua/LuaManager$GlobalObject$TimSortComparator;
  static final boolean $assertionsDisabled;
    descriptor: Z
  public zombie.Lua.LuaManager$GlobalObject();
    descriptor: ()V

  public static zombie.core.skinnedmodel.model.Model loadVehicleModel(java.lang.String, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Lzombie/core/skinnedmodel/model/Model;

  public static zombie.core.skinnedmodel.model.Model loadStaticZomboidModel(java.lang.String, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Lzombie/core/skinnedmodel/model/Model;

  public static zombie.core.skinnedmodel.model.Model loadSkinnedZomboidModel(java.lang.String, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Lzombie/core/skinnedmodel/model/Model;

  public static zombie.core.skinnedmodel.model.Model loadZomboidModel(java.lang.String, java.lang.String, java.lang.String, java.lang.String, boolean);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)Lzombie/core/skinnedmodel/model/Model;

  public static void setModelMetaData(java.lang.String, java.lang.String, java.lang.String, java.lang.String, boolean);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)V

  public static void reloadModelsMatching(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static zombie.radio.StorySounds.SLSoundManager getSLSoundManager();
    descriptor: ()Lzombie/radio/StorySounds/SLSoundManager;

  public static zombie.radio.RadioAPI getRadioAPI();
    descriptor: ()Lzombie/radio/RadioAPI;

  public static zombie.characters.IsoGameCharacter getBehaviourDebugPlayer();
    descriptor: ()Lzombie/characters/IsoGameCharacter;

  public static void setBehaviorStep(boolean);
    descriptor: (Z)V

  public static zombie.iso.IsoPuddles getPuddlesManager();
    descriptor: ()Lzombie/iso/IsoPuddles;

  public static java.util.ArrayList<zombie.characters.animals.AnimalDefinitions> getAllAnimalsDefinitions();
    descriptor: ()Ljava/util/ArrayList;

  public static void setPuddles(float);
    descriptor: (F)V

  public static float fastfloor(float);
    descriptor: (F)F

  public static zombie.radio.ZomboidRadio getZomboidRadio();
    descriptor: ()Lzombie/radio/ZomboidRadio;

  public static java.lang.String getRandomUUID();
    descriptor: ()Ljava/lang/String;

  public static boolean sendItemListNet(zombie.characters.IsoPlayer, java.util.ArrayList<zombie.inventory.InventoryItem>, zombie.characters.IsoPlayer, java.lang.String, java.lang.String);
    descriptor: (Lzombie/characters/IsoPlayer;Ljava/util/ArrayList;Lzombie/characters/IsoPlayer;Ljava/lang/String;Ljava/lang/String;)Z

  public static se.krka.kahlua.vm.KahluaTable convertToPZNetTable(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaTable;

  public static boolean instof(java.lang.Object, java.lang.String);
    descriptor: (Ljava/lang/Object;Ljava/lang/String;)Z

  public static java.lang.String typeof(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/String;

  public static java.lang.String getClassSimpleName(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/String;

  public static void serverConnect(java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, boolean, boolean, int, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;ZZILjava/lang/String;)V

  public static void serverConnectCoop(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void sendPing();
    descriptor: ()V

  public static void connectionManagerLog(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)V

  public static void forceDisconnect();
    descriptor: ()V

  public static boolean checkPermissions(zombie.characters.IsoPlayer, zombie.characters.Capability);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/characters/Capability;)Z

  public static void backToSinglePlayer();
    descriptor: ()V

  public static boolean isIngameState();
    descriptor: ()Z

  public static se.krka.kahlua.vm.KahluaTable getPerformanceLocal();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static se.krka.kahlua.vm.KahluaTable getNetworkLocal();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static se.krka.kahlua.vm.KahluaTable getGameLocal();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static se.krka.kahlua.vm.KahluaTable getPerformanceRemote();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static se.krka.kahlua.vm.KahluaTable getNetworkRemote();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static se.krka.kahlua.vm.KahluaTable getGameRemote();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static void toggleStatisticsTransmission();
    descriptor: ()V

  public static se.krka.kahlua.vm.KahluaTable getMPStatus();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static boolean canConnect();
    descriptor: ()Z

  public static java.lang.String getReconnectCountdownTimer();
    descriptor: ()Ljava/lang/String;

  public static void sendAnimalGenome(zombie.characters.animals.IsoAnimal);
    descriptor: (Lzombie/characters/animals/IsoAnimal;)V

  public static zombie.characters.animals.IsoAnimal addAnimal(zombie.iso.IsoCell, int, int, int, java.lang.String, zombie.characters.animals.datas.AnimalBreed, boolean);
    descriptor: (Lzombie/iso/IsoCell;IIILjava/lang/String;Lzombie/characters/animals/datas/AnimalBreed;Z)Lzombie/characters/animals/IsoAnimal;

  public static zombie.characters.animals.IsoAnimal addAnimal(zombie.iso.IsoCell, int, int, int, java.lang.String, zombie.characters.animals.datas.AnimalBreed);
    descriptor: (Lzombie/iso/IsoCell;IIILjava/lang/String;Lzombie/characters/animals/datas/AnimalBreed;)Lzombie/characters/animals/IsoAnimal;

  public static void removeAnimal(int);
    descriptor: (I)V

  public static zombie.characters.IsoGameCharacter getFakeAttacker();
    descriptor: ()Lzombie/characters/IsoGameCharacter;

  public static void sendHitZombie(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public static void sendHitPlayer(zombie.characters.IsoPlayer, java.lang.String, java.lang.String);
    descriptor: (Lzombie/characters/IsoPlayer;Ljava/lang/String;Ljava/lang/String;)V

  public static void sendHitVehicle(zombie.characters.IsoGameCharacter, java.lang.String, boolean, java.lang.String);
    descriptor: (Lzombie/characters/IsoGameCharacter;Ljava/lang/String;ZLjava/lang/String;)V

  public static void requestUsers();
    descriptor: ()V

  public static void requestPVPEvents();
    descriptor: ()V

  public static void clearPVPEvents();
    descriptor: ()V

  public static java.util.ArrayList<zombie.characters.NetworkUser> getUsers();
    descriptor: ()Ljava/util/ArrayList;

  public static void networkUserAction(java.lang.String, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V

  public static void banUnbanUserAction(java.lang.String, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V

  public static void teleportUserAction(java.lang.String, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V

  public static void teleportToHimUserAction(java.lang.String, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V

  public static void requestRoles();
    descriptor: ()V

  public static java.util.ArrayList<zombie.characters.Role> getRoles();
    descriptor: ()Ljava/util/ArrayList;

  public static java.util.ArrayList<zombie.characters.Capability> getCapabilities();
    descriptor: ()Ljava/util/ArrayList;

  public static void addRole(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void setupRole(zombie.characters.Role, java.lang.String, zombie.core.Color, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lzombie/characters/Role;Ljava/lang/String;Lzombie/core/Color;Lse/krka/kahlua/vm/KahluaTable;)V

  public static void deleteRole(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void setDefaultRoleFor(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)V

  public static void moveRole(byte, java.lang.String);
    descriptor: (BLjava/lang/String;)V

  public static zombie.network.WarManager$War getWarNearest();
    descriptor: ()Lzombie/network/WarManager$War;

  public static java.util.ArrayList<zombie.network.WarManager$War> getWars();
    descriptor: ()Ljava/util/ArrayList;

  public static zombie.iso.objects.IsoHutch getHutch(int, int, int);
    descriptor: (III)Lzombie/iso/objects/IsoHutch;

  public static zombie.characters.animals.IsoAnimal getAnimal(int);
    descriptor: (I)Lzombie/characters/animals/IsoAnimal;

  public static void sendAddAnimalFromHandsInTrailer(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle);
    descriptor: (Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;)V

  public static void sendAddAnimalFromHandsInTrailer(zombie.iso.objects.IsoDeadBody, zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle);
    descriptor: (Lzombie/iso/objects/IsoDeadBody;Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;)V

  public static void sendAddAnimalInTrailer(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle);
    descriptor: (Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;)V

  public static void sendAddAnimalInTrailer(zombie.iso.objects.IsoDeadBody, zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle);
    descriptor: (Lzombie/iso/objects/IsoDeadBody;Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;)V

  public static void sendRemoveAnimalFromTrailer(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle);
    descriptor: (Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;)V

  public static void sendRemoveAndGrabAnimalFromTrailer(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;Lzombie/inventory/InventoryItem;)V

  public static void sendRemoveAndGrabAnimalFromTrailer(zombie.iso.objects.IsoDeadBody, zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/iso/objects/IsoDeadBody;Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;Lzombie/inventory/InventoryItem;)V

  public static void sendPickupAnimal(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.inventory.types.AnimalInventoryItem);
    descriptor: (Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/inventory/types/AnimalInventoryItem;)V

  public static void sendPickupAnimalFromTrap(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.inventory.types.AnimalInventoryItem);
    descriptor: (Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/inventory/types/AnimalInventoryItem;)V

  public static void sendButcherAnimal(zombie.iso.objects.IsoDeadBody, zombie.characters.IsoPlayer);
    descriptor: (Lzombie/iso/objects/IsoDeadBody;Lzombie/characters/IsoPlayer;)V

  public static void sendFeedAnimalFromHand(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/inventory/InventoryItem;)V

  public static void sendHutchGrabAnimal(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.iso.IsoObject, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/iso/IsoObject;Lzombie/inventory/InventoryItem;)V

  public static void sendHutchGrabCorpseAction(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.iso.IsoObject, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/iso/IsoObject;Lzombie/inventory/InventoryItem;)V

  public static void sendHutchRemoveAnimalAction(zombie.characters.animals.IsoAnimal, zombie.characters.IsoPlayer, zombie.iso.IsoObject);
    descriptor: (Lzombie/characters/animals/IsoAnimal;Lzombie/characters/IsoPlayer;Lzombie/iso/IsoObject;)V

  public static void sendCorpse(zombie.iso.objects.IsoDeadBody);
    descriptor: (Lzombie/iso/objects/IsoDeadBody;)V

  public static java.util.ArrayList<zombie.scripting.objects.Item> getAllItems();
    descriptor: ()Ljava/util/ArrayList;

  public static void scoreboardUpdate();
    descriptor: ()V

  public static void save(boolean);
    descriptor: (Z)V

  public static void saveGame();
    descriptor: ()V

  public static java.util.ArrayList<zombie.scripting.objects.Recipe> getAllRecipes();
    descriptor: ()Ljava/util/ArrayList;

  public static void requestUserlog(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void addUserlog(java.lang.String, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V

  public static void removeUserlog(java.lang.String, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V

  public static java.lang.String tabToX(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)Ljava/lang/String;

  public static boolean isType(java.lang.Object, java.lang.String);
    descriptor: (Ljava/lang/Object;Ljava/lang/String;)Z

  public static float isoToScreenX(int, float, float, float);
    descriptor: (IFFF)F

  public static float isoToScreenY(int, float, float, float);
    descriptor: (IFFF)F

  public static float screenToIsoX(int, float, float, float);
    descriptor: (IFFF)F

  public static float screenToIsoY(int, float, float, float);
    descriptor: (IFFF)F

  public static zombie.BaseAmbientStreamManager getAmbientStreamManager();
    descriptor: ()Lzombie/BaseAmbientStreamManager;

  public static zombie.ai.sadisticAIDirector.SleepingEvent getSleepingEvent();
    descriptor: ()Lzombie/ai/sadisticAIDirector/SleepingEvent;

  public static void setPlayerButtonsActive(int, boolean);
    descriptor: (IZ)V

  public static void setIgnoreInputsForDirection(int, boolean);
    descriptor: (IZ)V

  public static void setJoypadIgnoreAim(int, boolean);
    descriptor: (IZ)V

  public static void setJoypadIgnoreAimUntilCentered(int, boolean);
    descriptor: (IZ)V

  public static void setActivePlayer(int);
    descriptor: (I)V

  public static zombie.characters.IsoPlayer getPlayer();
    descriptor: ()Lzombie/characters/IsoPlayer;

  public static int getNumActivePlayers();
    descriptor: ()I

  public static void playServerSound(java.lang.String, zombie.iso.IsoGridSquare);
    descriptor: (Ljava/lang/String;Lzombie/iso/IsoGridSquare;)V

  public static int getMaxActivePlayers();
    descriptor: ()I

  public static int getPlayerScreenLeft(int);
    descriptor: (I)I

  public static int getPlayerScreenTop(int);
    descriptor: (I)I

  public static int getPlayerScreenWidth(int);
    descriptor: (I)I

  public static int getPlayerScreenHeight(int);
    descriptor: (I)I

  public static zombie.characters.IsoPlayer getPlayerByOnlineID(int);
    descriptor: (I)Lzombie/characters/IsoPlayer;

  public static void initUISystem();
    descriptor: ()V

  public static zombie.core.PerformanceSettings getPerformance();
    descriptor: ()Lzombie/core/PerformanceSettings;

  public static zombie.WorldSoundManager getWorldSoundManager();
    descriptor: ()Lzombie/WorldSoundManager;

  public static zombie.characters.animals.AnimalChunk getAnimalChunk(int, int);
    descriptor: (II)Lzombie/characters/animals/AnimalChunk;

  public static void AddWorldSound(zombie.characters.IsoPlayer, int, int);
    descriptor: (Lzombie/characters/IsoPlayer;II)V

  public static void AddNoiseToken(zombie.iso.IsoGridSquare, int);
    descriptor: (Lzombie/iso/IsoGridSquare;I)V

  public static void pauseSoundAndMusic();
    descriptor: ()V

  public static void resumeSoundAndMusic();
    descriptor: ()V

  public static boolean isDemo();
    descriptor: ()Z

  public static long getTimeInMillis();
    descriptor: ()J

  public static se.krka.kahlua.vm.Coroutine getCurrentCoroutine();
    descriptor: ()Lse/krka/kahlua/vm/Coroutine;

  public static java.lang.Object reloadLuaFile(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/Object;

  public static java.lang.Object reloadServerLuaFile(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/Object;

  public static void setSpawnRegion(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static se.krka.kahlua.vm.KahluaTable getServerSpawnRegions();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static zombie.network.ServerOptions getServerOptions();
    descriptor: ()Lzombie/network/ServerOptions;

  public static java.lang.String getServerName();
    descriptor: ()Ljava/lang/String;

  public static java.lang.String getServerIP();
    descriptor: ()Ljava/lang/String;

  public static java.lang.String getServerPort();
    descriptor: ()Ljava/lang/String;

  public static boolean isShowConnectionInfo();
    descriptor: ()Z

  public static void setShowConnectionInfo(boolean);
    descriptor: (Z)V

  public static boolean isShowServerInfo();
    descriptor: ()Z

  public static void setShowServerInfo(boolean);
    descriptor: (Z)V

  public static zombie.characters.IsoPlayer getSpecificPlayer(int);
    descriptor: (I)Lzombie/characters/IsoPlayer;

  public static float getCameraOffX();
    descriptor: ()F

  public static se.krka.kahlua.vm.KahluaTable getLatestSave();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static boolean isCurrentExecutionPoint(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)Z

  public static void toggleBreakOnChange(se.krka.kahlua.vm.KahluaTable, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)V

  public static boolean isDebugEnabled();
    descriptor: ()Z

  public static void toggleBreakOnRead(se.krka.kahlua.vm.KahluaTable, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)V

  public static void toggleBreakpoint(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)V

  public static void sendVisual(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public static void sendSyncPlayerFields(zombie.characters.IsoPlayer, byte);
    descriptor: (Lzombie/characters/IsoPlayer;B)V

  public static void sendClothing(zombie.characters.IsoPlayer, zombie.scripting.objects.ItemBodyLocation, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/scripting/objects/ItemBodyLocation;Lzombie/inventory/InventoryItem;)V

  public static void syncVisuals(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public static void syncClothingFields(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public static void sendEquip(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public static void sendDamage(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public static void sendPlayerEffects(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public static void sendItemStats(zombie.inventory.InventoryItem);
    descriptor: (Lzombie/inventory/InventoryItem;)V

  public static boolean hasDataReadBreakpoint(se.krka.kahlua.vm.KahluaTable, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)Z

  public static boolean hasDataBreakpoint(se.krka.kahlua.vm.KahluaTable, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)Z

  public static boolean hasBreakpoint(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)Z

  public static int getLoadedLuaCount();
    descriptor: ()I

  public static java.lang.String getLoadedLua(int);
    descriptor: (I)Ljava/lang/String;

  public static boolean isServer();
    descriptor: ()Z

  public static boolean isServerSoftReset();
    descriptor: ()Z

  public static boolean isClient();
    descriptor: ()Z

  public static boolean isMultiplayer();
    descriptor: ()Z

  public static boolean canSeePlayerStats();
    descriptor: ()Z

  public static java.lang.String getAccessLevel();
    descriptor: ()Ljava/lang/String;

  public static boolean haveAccess(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static java.util.ArrayList<zombie.characters.IsoPlayer> getOnlinePlayers();
    descriptor: ()Ljava/util/ArrayList;

  public static boolean getDebug();
    descriptor: ()Z

  public static float getCameraOffY();
    descriptor: ()F

  public static se.krka.kahlua.vm.KahluaTable createRegionFile();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static se.krka.kahlua.vm.KahluaTable getMapDirectoryTable();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static void deleteDatabase(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void deleteSave(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void sendPlayerExtraInfo(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public static java.lang.String getServerAddressFromArgs();
    descriptor: ()Ljava/lang/String;

  public static java.lang.String getServerPasswordFromArgs();
    descriptor: ()Ljava/lang/String;

  public static java.lang.String getServerListFile();
    descriptor: ()Ljava/lang/String;

  public static void addServerToAccountList(zombie.network.Server);
    descriptor: (Lzombie/network/Server;)V

  public static void updateServerToAccountList(zombie.network.Server);
    descriptor: (Lzombie/network/Server;)V

  public static void deleteServerToAccountList(zombie.network.Server);
    descriptor: (Lzombie/network/Server;)V

  public static void addAccountToAccountList(zombie.network.Server, zombie.network.Account);
    descriptor: (Lzombie/network/Server;Lzombie/network/Account;)V

  public static void updateAccountToAccountList(zombie.network.Account);
    descriptor: (Lzombie/network/Account;)V

  public static void deleteAccountToAccountList(zombie.network.Account);
    descriptor: (Lzombie/network/Account;)V

  public static se.krka.kahlua.vm.KahluaTable getServerList();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static void ping(java.lang.String, java.lang.String, java.lang.String, java.lang.String, boolean);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)V

  public static void getCustomizationData(java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, boolean);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)V

  public static zombie.combat.CombatConfig getCombatConfig();
    descriptor: ()Lzombie/combat/CombatConfig;

  public static void stopPing();
    descriptor: ()V

  public static se.krka.kahlua.vm.KahluaTable transformIntoKahluaTable(java.util.HashMap<java.lang.Object, java.lang.Object>);
    descriptor: (Ljava/util/HashMap;)Lse/krka/kahlua/vm/KahluaTable;

  public static java.util.ArrayList<java.io.File> getSaveDirectory(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/util/ArrayList;

  public static se.krka.kahlua.vm.KahluaTable getFullSaveDirectoryTable();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static java.lang.String getSaveName(java.io.File);
    descriptor: (Ljava/io/File;)Ljava/lang/String;

  public static se.krka.kahlua.vm.KahluaTable getSaveDirectoryTable();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static java.lang.String getCurrentSaveName();
    descriptor: ()Ljava/lang/String;

  public static java.util.List<java.lang.String> getMods();
    descriptor: ()Ljava/util/List;

  public static void doChallenge(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V

  public static void doTutorial(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V

  public static void setMinMaxZombiesPerChunk(float, float);
    descriptor: (FF)V

  public static void deleteAllGameModeSaves(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void sledgeDestroy(zombie.iso.IsoObject);
    descriptor: (Lzombie/iso/IsoObject;)V

  public static void getBannedIPs();
    descriptor: ()V

  public static void getBannedSteamIDs();
    descriptor: ()V

  public static void getTickets(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void addTicket(java.lang.String, java.lang.String, int);
    descriptor: (Ljava/lang/String;Ljava/lang/String;I)V

  public static void viewedTicket(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)V

  public static void removeTicket(int);
    descriptor: (I)V

  public static void acceptFactionInvite(zombie.characters.Faction, java.lang.String, java.lang.String, boolean);
    descriptor: (Lzombie/characters/Faction;Ljava/lang/String;Ljava/lang/String;Z)V

  public static void sendFactionChangeOwner(zombie.characters.Faction, java.lang.String);
    descriptor: (Lzombie/characters/Faction;Ljava/lang/String;)V

  public static void sendFactionChangeTag(zombie.characters.Faction);
    descriptor: (Lzombie/characters/Faction;)V

  public static void sendFactionChangeTitle(zombie.characters.Faction, java.lang.String);
    descriptor: (Lzombie/characters/Faction;Ljava/lang/String;)V

  public static void sendFactionCreate(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)V

  public static void sendFactionDisband(zombie.characters.Faction);
    descriptor: (Lzombie/characters/Faction;)V

  public static void sendFactionInvite(zombie.characters.Faction, java.lang.String, java.lang.String);
    descriptor: (Lzombie/characters/Faction;Ljava/lang/String;Ljava/lang/String;)V

  public static void sendFactionRemoveMember(zombie.characters.Faction, java.lang.String);
    descriptor: (Lzombie/characters/Faction;Ljava/lang/String;)V

  public static void sendFactionStatsChange(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public static void sendSafehouseInvite(zombie.iso.areas.SafeHouse, java.lang.String, java.lang.String);
    descriptor: (Lzombie/iso/areas/SafeHouse;Ljava/lang/String;Ljava/lang/String;)V

  public static void acceptSafehouseInvite(zombie.iso.areas.SafeHouse, java.lang.String, java.lang.String, boolean);
    descriptor: (Lzombie/iso/areas/SafeHouse;Ljava/lang/String;Ljava/lang/String;Z)V

  public static void sendSafehouseChangeMember(zombie.iso.areas.SafeHouse, java.lang.String);
    descriptor: (Lzombie/iso/areas/SafeHouse;Ljava/lang/String;)V

  public static void sendSafehouseChangeOwner(zombie.iso.areas.SafeHouse, java.lang.String);
    descriptor: (Lzombie/iso/areas/SafeHouse;Ljava/lang/String;)V

  public static void sendSafehouseChangeRespawn(zombie.iso.areas.SafeHouse, java.lang.String, boolean);
    descriptor: (Lzombie/iso/areas/SafeHouse;Ljava/lang/String;Z)V

  public static void sendSafehouseChangeTitle(zombie.iso.areas.SafeHouse, java.lang.String);
    descriptor: (Lzombie/iso/areas/SafeHouse;Ljava/lang/String;)V

  public static void sendSafezoneClaim(java.lang.String, int, int, int, int, java.lang.String);
    descriptor: (Ljava/lang/String;IIIILjava/lang/String;)V

  public static void sendSafehouseClaim(zombie.iso.IsoGridSquare, zombie.characters.IsoPlayer, java.lang.String);
    descriptor: (Lzombie/iso/IsoGridSquare;Lzombie/characters/IsoPlayer;Ljava/lang/String;)V

  public static void sendSafehouseRelease(zombie.iso.areas.SafeHouse);
    descriptor: (Lzombie/iso/areas/SafeHouse;)V

  public static void createHordeFromTo(float, float, float, float, int);
    descriptor: (FFFFI)V

  public static void createHordeInAreaTo(int, int, int, int, int, int, int);
    descriptor: (IIIIIII)V

  public static void spawnHorde(float, float, float, float, float, int);
    descriptor: (FFFFFI)V

  public static zombie.characters.IsoZombie createZombie(float, float, float, zombie.characters.SurvivorDesc, int, zombie.iso.IsoDirections);
    descriptor: (FFFLzombie/characters/SurvivorDesc;ILzombie/iso/IsoDirections;)Lzombie/characters/IsoZombie;

  public static void triggerEvent(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void triggerEvent(java.lang.String, java.lang.Object);
    descriptor: (Ljava/lang/String;Ljava/lang/Object;)V

  public static void triggerEvent(java.lang.String, java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/String;Ljava/lang/Object;Ljava/lang/Object;)V

  public static void triggerEvent(java.lang.String, java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/String;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V

  public static void triggerEvent(java.lang.String, java.lang.Object, java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/String;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V

  public static void debugLuaTable(java.lang.Object, int);
    descriptor: (Ljava/lang/Object;I)V

  public static void debugLuaTable(java.lang.Object);
    descriptor: (Ljava/lang/Object;)V

  public static void sendItemsInContainer(zombie.iso.IsoObject, zombie.inventory.ItemContainer);
    descriptor: (Lzombie/iso/IsoObject;Lzombie/inventory/ItemContainer;)V

  public static se.krka.kahlua.vm.KahluaTable getModDirectoryTable();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static zombie.gameStates.ChooseGameInfo$Mod getModInfoByID(java.lang.String);
    descriptor: (Ljava/lang/String;)Lzombie/gameStates/ChooseGameInfo$Mod;

  public static zombie.gameStates.ChooseGameInfo$Mod getModInfo(java.lang.String);
    descriptor: (Ljava/lang/String;)Lzombie/gameStates/ChooseGameInfo$Mod;

  public static java.util.ArrayList<java.lang.String> getMapFoldersForMod(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/util/ArrayList;

  public static boolean spawnpointsExistsForMod(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)Z

  public static java.lang.String getFileSeparator();
    descriptor: ()Ljava/lang/String;

  public static zombie.scripting.ScriptManager getScriptManager();
    descriptor: ()Lzombie/scripting/ScriptManager;

  public static boolean checkSaveFolderExists(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static java.lang.String getAbsoluteSaveFolderName(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static boolean checkSaveFileExists(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static boolean checkSavePlayerExists();
    descriptor: ()Z

  public static boolean cacheFileExists(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static boolean fileExists(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static boolean serverFileExists(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static void takeScreenshot();
    descriptor: ()V

  public static void takeScreenshot(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static boolean checkStringPattern(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static zombie.inventory.InventoryItem instanceItem(zombie.scripting.objects.Item);
    descriptor: (Lzombie/scripting/objects/Item;)Lzombie/inventory/InventoryItem;

  public static zombie.inventory.InventoryItem instanceItem(java.lang.String);
    descriptor: (Ljava/lang/String;)Lzombie/inventory/InventoryItem;

  public static zombie.inventory.InventoryItem instanceItem(java.lang.String, float);
    descriptor: (Ljava/lang/String;F)Lzombie/inventory/InventoryItem;

  public static zombie.inventory.InventoryItem instanceItem(zombie.scripting.objects.ItemKey);
    descriptor: (Lzombie/scripting/objects/ItemKey;)Lzombie/inventory/InventoryItem;

  public static zombie.scripting.objects.Item createNewScriptItem(java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Lzombie/scripting/objects/Item;

  public static zombie.scripting.objects.Item cloneItemType(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)Lzombie/scripting/objects/Item;

  public static java.lang.String moduleDotType(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

  public static java.lang.Object require(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/Object;

  public static zombie.core.SpriteRenderer getRenderer();
    descriptor: ()Lzombie/core/SpriteRenderer;

  public static zombie.GameTime getGameTime();
    descriptor: ()Lzombie/GameTime;

  public static java.lang.Double getMaxPlayers();
    descriptor: ()Ljava/lang/Double;

  public static void callLua(java.lang.String, java.lang.Object);
    descriptor: (Ljava/lang/String;Ljava/lang/Object;)V

  public static java.util.ArrayList<java.lang.Object> callLuaReturn(java.lang.String, java.util.ArrayList<java.lang.Object>);
    descriptor: (Ljava/lang/String;Ljava/util/ArrayList;)Ljava/util/ArrayList;

  public static java.lang.Boolean callLuaBool(java.lang.String, java.lang.Object);
    descriptor: (Ljava/lang/String;Ljava/lang/Object;)Ljava/lang/Boolean;

  public static zombie.iso.IsoWorld getWorld();
    descriptor: ()Lzombie/iso/IsoWorld;

  public static zombie.iso.IsoCell getCell();
    descriptor: ()Lzombie/iso/IsoCell;

  public static java.lang.Double getCellSizeInChunks();
    descriptor: ()Ljava/lang/Double;

  public static java.lang.Double getCellSizeInSquares();
    descriptor: ()Ljava/lang/Double;

  public static java.lang.Double getChunkSizeInSquares();
    descriptor: ()Ljava/lang/Double;

  public static java.lang.Double getMinimumWorldLevel();
    descriptor: ()Ljava/lang/Double;

  public static java.lang.Double getMaximumWorldLevel();
    descriptor: ()Ljava/lang/Double;

  public static zombie.SandboxOptions getSandboxOptions();
    descriptor: ()Lzombie/SandboxOptions;

  public static java.io.DataOutputStream getFileOutput(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/io/DataOutputStream;

  public static java.lang.String getLastStandPlayersDirectory();
    descriptor: ()Ljava/lang/String;

  public static java.util.List<java.lang.String> getLastStandPlayerFileNames();
    descriptor: ()Ljava/util/List;

  public static java.util.List<java.io.BufferedReader> getAllSavedPlayers() throws java.io.IOException;
    descriptor: ()Ljava/util/List;

  public static java.util.List<java.lang.String> getSandboxPresets();
    descriptor: ()Ljava/util/List;

  public static void deleteSandboxPreset(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static java.io.BufferedReader getFileReader(java.lang.String, boolean) throws java.io.IOException;
    descriptor: (Ljava/lang/String;Z)Ljava/io/BufferedReader;

  public static java.io.BufferedReader getModFileReader(java.lang.String, java.lang.String, boolean) throws java.io.IOException;
    descriptor: (Ljava/lang/String;Ljava/lang/String;Z)Ljava/io/BufferedReader;

  public static java.util.ArrayList<java.lang.String> listFilesInZomboidLuaDirectory(java.lang.String) throws java.io.IOException;
    descriptor: (Ljava/lang/String;)Ljava/util/ArrayList;

  public static java.util.ArrayList<java.lang.String> listFilesInModDirectory(java.lang.String, java.lang.String) throws java.io.IOException;
    descriptor: (Ljava/lang/String;Ljava/lang/String;)Ljava/util/ArrayList;

  private static void listFilesInDirectoryAux(java.lang.String, java.util.ArrayList<java.lang.String>) throws java.io.IOException;
    descriptor: (Ljava/lang/String;Ljava/util/ArrayList;)V

  public static void refreshAnimSets(boolean);
    descriptor: (Z)V

  public static void reloadActionGroups();
    descriptor: ()V

  public static zombie.Lua.LuaManager$GlobalObject$LuaFileWriter getModFileWriter(java.lang.String, java.lang.String, boolean, boolean);
    descriptor: (Ljava/lang/String;Ljava/lang/String;ZZ)Lzombie/Lua/LuaManager$GlobalObject$LuaFileWriter;

  public static void updateFire();
    descriptor: ()V

  public static void deletePlayerFromDatabase(java.lang.String, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V

  public static boolean checkPlayerExistsInDatabase(java.lang.String, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Z

  public static void deletePlayerSave(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static int getControllerCount();
    descriptor: ()I

  public static boolean isControllerConnected(int);
    descriptor: (I)Z

  public static java.lang.String getControllerGUID(int);
    descriptor: (I)Ljava/lang/String;

  public static java.lang.String getControllerName(int);
    descriptor: (I)Ljava/lang/String;

  public static float getControllerAxisValue(int, int);
    descriptor: (II)F

  public static float getControllerDeadZone(int, int);
    descriptor: (II)F

  public static void setControllerDeadZone(int, int, float);
    descriptor: (IIF)V

  public static void saveControllerSettings(int);
    descriptor: (I)V

  public static float getControllerPovX(int);
    descriptor: (I)F

  public static float getControllerPovY(int);
    descriptor: (I)F

  public static void reloadControllerConfigFiles();
    descriptor: ()V

  public static boolean isJoypadDown(int);
    descriptor: (I)Z

  public static boolean isJoypadLTPressed(int);
    descriptor: (I)Z

  public static boolean isJoypadRTPressed(int);
    descriptor: (I)Z

  public static boolean isJoypadLeftStickButtonPressed(int);
    descriptor: (I)Z

  public static boolean isJoypadRightStickButtonPressed(int);
    descriptor: (I)Z

  public static float getJoypadAimingAxisX(int);
    descriptor: (I)F

  public static float getJoypadAimingAxisY(int);
    descriptor: (I)F

  public static float getJoypadMovementAxisX(int);
    descriptor: (I)F

  public static float getJoypadMovementAxisY(int);
    descriptor: (I)F

  public static boolean wasMouseActiveMoreRecentlyThanJoypad();
    descriptor: ()Z

  public static void activateJoypadOnSteamDeck();
    descriptor: ()V

  public static boolean reactivateJoypadAfterResetLua();
    descriptor: ()Z

  public static boolean isJoypadConnected(int);
    descriptor: (I)Z

  private static void addPlayerToWorld(int, zombie.characters.IsoPlayer, boolean);
    descriptor: (ILzombie/characters/IsoPlayer;Z)V

  public static int toInt(double);
    descriptor: (D)I

  public static java.lang.String getClientUsername();
    descriptor: ()Ljava/lang/String;

  private static void assignUsername(zombie.characters.IsoPlayer, int, java.lang.String);
    descriptor: (Lzombie/characters/IsoPlayer;ILjava/lang/String;)V

  public static void setPlayerJoypad(int, int, zombie.characters.IsoPlayer, java.lang.String, boolean);
    descriptor: (IILzombie/characters/IsoPlayer;Ljava/lang/String;Z)V

  public static void setPlayerMouse(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public static void revertToKeyboardAndMouse();
    descriptor: ()V

  public static void revertToKeyboardAndMouseFromMainMenu();
    descriptor: ()V

  public static boolean isJoypadUp(int);
    descriptor: (I)Z

  public static boolean isJoypadLeft(int);
    descriptor: (I)Z

  public static boolean isJoypadRight(int);
    descriptor: (I)Z

  public static boolean isJoypadLBPressed(int);
    descriptor: (I)Z

  public static boolean isJoypadRBPressed(int);
    descriptor: (I)Z

  public static int getButtonCount(int);
    descriptor: (I)I

  public static void setDebugToggleControllerPluggedIn(int);
    descriptor: (I)V

  public static java.lang.String lineSeparator();
    descriptor: ()Ljava/lang/String;

  public static zombie.Lua.LuaManager$GlobalObject$LuaFileWriter getFileWriter(java.lang.String, boolean, boolean);
    descriptor: (Ljava/lang/String;ZZ)Lzombie/Lua/LuaManager$GlobalObject$LuaFileWriter;

  public static void createStory(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void createWorld(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static java.lang.String sanitizeWorldName(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static void forceChangeState(zombie.gameStates.GameState);
    descriptor: (Lzombie/gameStates/GameState;)V

  public static void endFileOutput();
    descriptor: ()V

  public static java.io.DataInputStream getFileInput(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/io/DataInputStream;

  public static java.io.DataInputStream getGameFilesInput(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/io/DataInputStream;

  public static java.io.BufferedReader getGameFilesTextInput(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/io/BufferedReader;

  public static void endTextFileInput();
    descriptor: ()V

  public static void endFileInput();
    descriptor: ()V

  public static se.krka.kahlua.vm.KahluaTable getFunctionsForFile(java.lang.String);
    descriptor: (Ljava/lang/String;)Lse/krka/kahlua/vm/KahluaTable;

  public static int getLineNumber(se.krka.kahlua.vm.LuaCallFrame);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;)I

  public static double ZombRand(double);
    descriptor: (D)D

  public static double ZombRandBetween(double, double);
    descriptor: (DD)D

  public static double ZombRand(double, double);
    descriptor: (DD)D

  public static float ZombRandFloat(float, float);
    descriptor: (FF)F

  public static java.lang.String getShortenedFilename(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static boolean isKeyDown(int);
    descriptor: (I)Z

  public static boolean isKeyDown(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static boolean isKeyDown(zombie.input.KeybindId);
    descriptor: (Lzombie/input/KeybindId;)Z

  public static boolean wasKeyDown(int);
    descriptor: (I)Z

  public static boolean wasKeyDown(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static boolean wasKeyDown(zombie.input.KeybindId);
    descriptor: (Lzombie/input/KeybindId;)Z

  public static boolean isKeyPressed(int);
    descriptor: (I)Z

  public static boolean isKeyPressed(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static boolean isKeyPressed(zombie.input.KeybindId);
    descriptor: (Lzombie/input/KeybindId;)Z

  public static zombie.audio.BaseSoundBank getBaseSoundBank();
    descriptor: ()Lzombie/audio/BaseSoundBank;

  public static zombie.audio.BaseSoundBank getFMODSoundBank();
    descriptor: ()Lzombie/audio/BaseSoundBank;

  public static boolean isSoundPlaying(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Z

  public static void stopSound(long);
    descriptor: (J)V

  public static boolean isShiftKeyDown();
    descriptor: ()Z

  public static boolean isCtrlKeyDown();
    descriptor: ()Z

  public static boolean isAltKeyDown();
    descriptor: ()Z

  public static boolean isMetaKeyDown();
    descriptor: ()Z

  public static void setZoomLevels(java.lang.Double...);
    descriptor: ([Ljava/lang/Double;)V

  public static zombie.core.Core getCore();
    descriptor: ()Lzombie/core/Core;

  public static boolean isAnimationRecorderActive();
    descriptor: ()Z

  public static void setAnimationRecorderActive(boolean);
    descriptor: (Z)V

  public static java.lang.String getISUIStackTrace(int);
    descriptor: (I)Ljava/lang/String;

  public static java.lang.String getGameVersion();
    descriptor: ()Ljava/lang/String;

  public static zombie.core.GameVersion getBreakModGameVersion();
    descriptor: ()Lzombie/core/GameVersion;

  public static zombie.iso.IsoGridSquare getSquare(double, double, double);
    descriptor: (DDD)Lzombie/iso/IsoGridSquare;

  public static zombie.debug.DebugOptions getDebugOptions();
    descriptor: ()Lzombie/debug/DebugOptions;

  public static void setShowPausedMessage(boolean);
    descriptor: (Z)V

  public static java.lang.String getFilenameOfCallframe(se.krka.kahlua.vm.LuaCallFrame);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;)Ljava/lang/String;

  public static java.lang.String getFilenameOfClosure(se.krka.kahlua.vm.LuaClosure);
    descriptor: (Lse/krka/kahlua/vm/LuaClosure;)Ljava/lang/String;

  public static int getFirstLineOfClosure(se.krka.kahlua.vm.LuaClosure);
    descriptor: (Lse/krka/kahlua/vm/LuaClosure;)I

  public static int getLocalVarCount(se.krka.kahlua.vm.Coroutine);
    descriptor: (Lse/krka/kahlua/vm/Coroutine;)I

  public static int getLocalVarCount(se.krka.kahlua.vm.LuaCallFrame);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;)I

  public static boolean isSystemLinux();
    descriptor: ()Z

  public static boolean isSystemMacOS();
    descriptor: ()Z

  public static boolean isSystemWindows();
    descriptor: ()Z

  public static boolean isModActive(zombie.gameStates.ChooseGameInfo$Mod);
    descriptor: (Lzombie/gameStates/ChooseGameInfo$Mod;)Z

  public static void openURl(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static boolean isDesktopOpenSupported();
    descriptor: ()Z

  public static void showFolderInDesktop(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static java.util.List<java.lang.String> getActivatedMods();
    descriptor: ()Ljava/util/List;

  public static void toggleModActive(zombie.gameStates.ChooseGameInfo$Mod, boolean);
    descriptor: (Lzombie/gameStates/ChooseGameInfo$Mod;Z)V

  public static void saveModsFile();
    descriptor: ()V

  private static void deleteSavefileFilesMatching(java.io.File, java.lang.String);
    descriptor: (Ljava/io/File;Ljava/lang/String;)V

  private static void deleteSavefileFilesMatchingInSubdirectories(java.io.File, java.lang.String);
    descriptor: (Ljava/io/File;Ljava/lang/String;)V

  public static void manipulateSavefile(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)V

  public static java.lang.String getLocalVarName(se.krka.kahlua.vm.Coroutine, int);
    descriptor: (Lse/krka/kahlua/vm/Coroutine;I)Ljava/lang/String;

  public static java.lang.String getLocalVarName(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)Ljava/lang/String;

  public static int getLocalVarStack(se.krka.kahlua.vm.Coroutine, int);
    descriptor: (Lse/krka/kahlua/vm/Coroutine;I)I

  public static int getLocalVarStackIndex(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public static int getCallframeTop(se.krka.kahlua.vm.Coroutine);
    descriptor: (Lse/krka/kahlua/vm/Coroutine;)I

  public static int getCoroutineTop(se.krka.kahlua.vm.Coroutine);
    descriptor: (Lse/krka/kahlua/vm/Coroutine;)I

  public static java.lang.Object getCoroutineObjStack(se.krka.kahlua.vm.Coroutine, int);
    descriptor: (Lse/krka/kahlua/vm/Coroutine;I)Ljava/lang/Object;

  public static java.lang.Object getCoroutineObjStackWithBase(se.krka.kahlua.vm.Coroutine, int);
    descriptor: (Lse/krka/kahlua/vm/Coroutine;I)Ljava/lang/Object;

  public static java.lang.String localVarName(se.krka.kahlua.vm.Coroutine, int);
    descriptor: (Lse/krka/kahlua/vm/Coroutine;I)Ljava/lang/String;

  public static se.krka.kahlua.vm.LuaCallFrame getCoroutineCallframeStack(se.krka.kahlua.vm.Coroutine, int);
    descriptor: (Lse/krka/kahlua/vm/Coroutine;I)Lse/krka/kahlua/vm/LuaCallFrame;

  public static java.util.ArrayList<java.lang.String> getLuaStackTrace();
    descriptor: ()Ljava/util/ArrayList;

  public static void createTile(java.lang.String, zombie.iso.IsoGridSquare);
    descriptor: (Ljava/lang/String;Lzombie/iso/IsoGridSquare;)V

  public static int getNumClassFunctions(java.lang.Object);
    descriptor: (Ljava/lang/Object;)I

  public static java.lang.reflect.Method getClassFunction(java.lang.Object, int);
    descriptor: (Ljava/lang/Object;I)Ljava/lang/reflect/Method;

  public static int getNumClassFields(java.lang.Object);
    descriptor: (Ljava/lang/Object;)I

  public static java.lang.reflect.Field getClassField(java.lang.Object, int);
    descriptor: (Ljava/lang/Object;I)Ljava/lang/reflect/Field;

  public static zombie.iso.IsoDirections getDirectionTo(zombie.characters.IsoGameCharacter, zombie.iso.IsoObject);
    descriptor: (Lzombie/characters/IsoGameCharacter;Lzombie/iso/IsoObject;)Lzombie/iso/IsoDirections;

  public static float translatePointXInOverheadMapToWindow(float, zombie.ui.UIElement, float, float);
    descriptor: (FLzombie/ui/UIElement;FF)F

  public static float translatePointYInOverheadMapToWindow(float, zombie.ui.UIElement, float, float);
    descriptor: (FLzombie/ui/UIElement;FF)F

  public static float translatePointXInOverheadMapToWorld(float, zombie.ui.UIElement, float, float);
    descriptor: (FLzombie/ui/UIElement;FF)F

  public static float translatePointYInOverheadMapToWorld(float, zombie.ui.UIElement, float, float);
    descriptor: (FLzombie/ui/UIElement;FF)F

  public static void drawOverheadMap(zombie.ui.UIElement, int, float, float, float);
    descriptor: (Lzombie/ui/UIElement;IFFF)V

  public static void assaultPlayer();
    descriptor: ()V

  public static zombie.iso.areas.isoregion.IsoRegionsRenderer isoRegionsRenderer();
    descriptor: ()Lzombie/iso/areas/isoregion/IsoRegionsRenderer;

  public static zombie.popman.ZombiePopulationRenderer zpopNewRenderer();
    descriptor: ()Lzombie/popman/ZombiePopulationRenderer;

  public static void zpopSpawnTimeToZero(int, int);
    descriptor: (II)V

  public static void zpopClearZombies(int, int);
    descriptor: (II)V

  public static void zpopSpawnNow(int, int);
    descriptor: (II)V

  public static void addVirtualZombie(int, int);
    descriptor: (II)V

  public static void luaDebug();
    descriptor: ()V

  public static void setAggroTarget(int, int, int);
    descriptor: (III)V

  public static void debugFullyStreamedIn(int, int);
    descriptor: (II)V

  public static java.lang.Object getClassFieldVal(java.lang.Object, java.lang.reflect.Field);
    descriptor: (Ljava/lang/Object;Ljava/lang/reflect/Field;)Ljava/lang/Object;

  public static java.lang.String getMethodParameter(java.lang.reflect.Method, int);
    descriptor: (Ljava/lang/reflect/Method;I)Ljava/lang/String;

  public static int getMethodParameterCount(java.lang.reflect.Method);
    descriptor: (Ljava/lang/reflect/Method;)I

  public static void breakpoint();
    descriptor: ()V

  public static int getLuaDebuggerErrorCount();
    descriptor: ()I

  public static java.util.ArrayList<java.lang.String> getLuaDebuggerErrors();
    descriptor: ()Ljava/util/ArrayList;

  public static void doLuaDebuggerAction(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static boolean isQuitCooldown();
    descriptor: ()Z

  public static int getGameSpeed();
    descriptor: ()I

  public static void setGameSpeed(int);
    descriptor: (I)V

  public static void stepForward();
    descriptor: ()V

  public static boolean isGamePaused();
    descriptor: ()Z

  public static int getMouseXScaled();
    descriptor: ()I

  public static int getMouseYScaled();
    descriptor: ()I

  public static int getMouseX();
    descriptor: ()I

  public static void setMouseXY(int, int);
    descriptor: (II)V

  public static boolean isMouseButtonDown(int);
    descriptor: (I)Z

  public static boolean isMouseButtonPressed(int);
    descriptor: (I)Z

  public static int getMouseY();
    descriptor: ()I

  public static zombie.BaseSoundManager getSoundManager();
    descriptor: ()Lzombie/BaseSoundManager;

  public static java.lang.String getLastPlayedDate(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static zombie.core.textures.Texture getTextureFromSaveDir(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)Lzombie/core/textures/Texture;

  public static se.krka.kahlua.vm.KahluaTable getSaveInfo(java.lang.String);
    descriptor: (Ljava/lang/String;)Lse/krka/kahlua/vm/KahluaTable;

  public static boolean renameSaveFile(java.lang.String, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Z

  private static boolean isInvalidForRenameSavefile(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static void setSavefilePlayer1(java.lang.String, java.lang.String, int);
    descriptor: (Ljava/lang/String;Ljava/lang/String;I)V

  public static int getServerSavedWorldVersion(java.lang.String);
    descriptor: (Ljava/lang/String;)I

  public static se.krka.kahlua.vm.KahluaTable getZombieInfo(zombie.characters.IsoZombie);
    descriptor: (Lzombie/characters/IsoZombie;)Lse/krka/kahlua/vm/KahluaTable;

  public static se.krka.kahlua.vm.KahluaTable getPlayerInfo(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)Lse/krka/kahlua/vm/KahluaTable;

  public static se.krka.kahlua.vm.KahluaTable getMapInfo(java.lang.String);
    descriptor: (Ljava/lang/String;)Lse/krka/kahlua/vm/KahluaTable;

  public static se.krka.kahlua.vm.KahluaTable getVehicleInfo(zombie.vehicles.BaseVehicle);
    descriptor: (Lzombie/vehicles/BaseVehicle;)Lse/krka/kahlua/vm/KahluaTable;

  public static java.util.ArrayList<java.lang.String> getLotDirectories();
    descriptor: ()Ljava/util/ArrayList;

  public static void useTextureFiltering(boolean);
    descriptor: (Z)V

  public static zombie.core.textures.Texture getTexture(java.lang.String);
    descriptor: (Ljava/lang/String;)Lzombie/core/textures/Texture;

  public static zombie.core.textures.Texture tryGetTexture(java.lang.String);
    descriptor: (Ljava/lang/String;)Lzombie/core/textures/Texture;

  public static void sendSecretKey(java.lang.String, java.lang.String, java.lang.String, int, java.lang.String, boolean, int, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;ILjava/lang/String;ZILjava/lang/String;)V

  public static void stopSendSecretKey();
    descriptor: ()V

  public static java.lang.String generateSecretKey();
    descriptor: ()Ljava/lang/String;

  public static void sendGoogleAuth(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)V

  public static zombie.core.textures.Texture createQRCodeTex(java.lang.String, java.lang.String) throws com.google.zxing.WriterException;
    descriptor: (Ljava/lang/String;Ljava/lang/String;)Lzombie/core/textures/Texture;

  public static zombie.core.textures.VideoTexture getVideo(java.lang.String, int, int);
    descriptor: (Ljava/lang/String;II)Lzombie/core/textures/VideoTexture;

  private static boolean hasRelativePath(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static zombie.ui.TextManager getTextManager();
    descriptor: ()Lzombie/ui/TextManager;

  public static void setProgressBarValue(zombie.characters.IsoPlayer, int);
    descriptor: (Lzombie/characters/IsoPlayer;I)V

  public static java.lang.String getText(java.lang.String, java.lang.Object...);
    descriptor: (Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;

  public static java.lang.String getTextOrNull(java.lang.String, java.lang.Object...);
    descriptor: (Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;

  public static java.lang.String getItemText(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static java.lang.String getTextMediaEN(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static java.lang.String getItemNameFromFullType(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static zombie.scripting.objects.Item getItem(java.lang.String);
    descriptor: (Ljava/lang/String;)Lzombie/scripting/objects/Item;

  public static java.lang.String getItemStaticModel(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static boolean isItemFood(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static java.lang.String getItemFoodType(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static boolean isItemFresh(java.lang.String, float);
    descriptor: (Ljava/lang/String;F)Z

  public static int getItemCount(java.lang.String);
    descriptor: (Ljava/lang/String;)I

  public static float getItemWeight(java.lang.String);
    descriptor: (Ljava/lang/String;)F

  public static float getItemActualWeight(java.lang.String);
    descriptor: (Ljava/lang/String;)F

  public static int getItemConditionMax(java.lang.String);
    descriptor: (Ljava/lang/String;)I

  public static java.lang.String getItemEvolvedRecipeName(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static boolean hasItemTag(java.lang.String, zombie.scripting.objects.ItemTag);
    descriptor: (Ljava/lang/String;Lzombie/scripting/objects/ItemTag;)Z

  public static java.lang.String getItemDisplayName(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static java.lang.String getItemName(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static java.lang.String getItemTextureName(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String getItemTextureColor(zombie.scripting.objects.Item, java.lang.String);
    descriptor: (Lzombie/scripting/objects/Item;Ljava/lang/String;)Ljava/lang/String;

  public static java.util.ArrayList<zombie.characters.animals.AnimalTracks> getAndFindNearestTracks(zombie.characters.IsoGameCharacter);
    descriptor: (Lzombie/characters/IsoGameCharacter;)Ljava/util/ArrayList;

  public static zombie.core.textures.Texture getItemTex(java.lang.String);
    descriptor: (Ljava/lang/String;)Lzombie/core/textures/Texture;

  public static java.lang.String getRecipeDisplayName(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static java.lang.String getMyDocumentFolder();
    descriptor: ()Ljava/lang/String;

  public static zombie.iso.sprite.IsoSpriteManager getSpriteManager(java.lang.String);
    descriptor: (Ljava/lang/String;)Lzombie/iso/sprite/IsoSpriteManager;

  public static zombie.iso.sprite.IsoSprite getSprite(java.lang.String);
    descriptor: (Ljava/lang/String;)Lzombie/iso/sprite/IsoSprite;

  public static void getServerModData();
    descriptor: ()V

  public static boolean isXBOXController();
    descriptor: ()Z

  public static boolean isPlaystationController(int);
    descriptor: (I)Z

  public static void sendClientCommand(java.lang.String, java.lang.String, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)V

  public static void sendClientCommand(zombie.characters.IsoPlayer, java.lang.String, java.lang.String, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lzombie/characters/IsoPlayer;Ljava/lang/String;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)V

  public static void sendServerCommand(java.lang.String, java.lang.String, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)V

  public static void sendServerCommand(zombie.characters.IsoPlayer, java.lang.String, java.lang.String, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lzombie/characters/IsoPlayer;Ljava/lang/String;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)V

  public void sendServerCommandV(java.lang.String, java.lang.String, java.lang.Object...);
    descriptor: (Ljava/lang/String;Ljava/lang/String;[Ljava/lang/Object;)V

  public void sendClientCommandV(zombie.characters.IsoPlayer, java.lang.String, java.lang.String, java.lang.Object...);
    descriptor: (Lzombie/characters/IsoPlayer;Ljava/lang/String;Ljava/lang/String;[Ljava/lang/Object;)V

  public static void addVariableToSyncList(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static java.lang.String getOnlineUsername();
    descriptor: ()Ljava/lang/String;

  public static boolean isValidUserName(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static java.lang.String getHourMinute();
    descriptor: ()Ljava/lang/String;

  public static void SendCommandToServer(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static boolean isAdmin();
    descriptor: ()Z

  public static boolean canModifyPlayerScoreboard();
    descriptor: ()Z

  public static boolean isAccessLevel(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static void sendHumanVisual(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public static void stopFire(java.lang.Object);
    descriptor: (Ljava/lang/Object;)V

  public static se.krka.kahlua.vm.KahluaTable sortBrowserList(se.krka.kahlua.j2se.KahluaTableImpl, java.lang.String, boolean, se.krka.kahlua.j2se.KahluaTableImpl);
    descriptor: (Lse/krka/kahlua/j2se/KahluaTableImpl;Ljava/lang/String;ZLse/krka/kahlua/j2se/KahluaTableImpl;)Lse/krka/kahlua/vm/KahluaTable;

  public static zombie.network.GameClient getGameClient();
    descriptor: ()Lzombie/network/GameClient;

  public static void sendRequestInventory(int, java.lang.String);
    descriptor: (ILjava/lang/String;)V

  public static void InvMngGetItem(long, java.lang.String, int, java.lang.String);
    descriptor: (JLjava/lang/String;ILjava/lang/String;)V

  public static void InvMngRemoveItem(long, int, java.lang.String);
    descriptor: (JILjava/lang/String;)V

  public static void InvMngUpdateItem(zombie.inventory.InventoryItem, int);
    descriptor: (Lzombie/inventory/InventoryItem;I)V

  public static java.util.ArrayList<zombie.characters.IsoPlayer> getConnectedPlayers();
    descriptor: ()Ljava/util/ArrayList;

  public static zombie.characters.IsoPlayer getPlayerFromUsername(java.lang.String);
    descriptor: (Ljava/lang/String;)Lzombie/characters/IsoPlayer;

  public static boolean isCoopHost();
    descriptor: ()Z

  public static void setAdmin();
    descriptor: ()V

  public static void addWarningPoint(java.lang.String, java.lang.String, int);
    descriptor: (Ljava/lang/String;Ljava/lang/String;I)V

  public static void disconnect();
    descriptor: ()V

  public static void writeLog(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)V

  public static void doKeyPress(boolean);
    descriptor: (Z)V

  public static java.util.Stack<zombie.scripting.objects.EvolvedRecipe> getEvolvedRecipes();
    descriptor: ()Ljava/util/Stack;

  public static zombie.iso.zones.Zone getZone(int, int, int);
    descriptor: (III)Lzombie/iso/zones/Zone;

  public static java.util.ArrayList<zombie.iso.zones.Zone> getZones(int, int, int);
    descriptor: (III)Ljava/util/ArrayList;

  public static zombie.iso.zones.VehicleZone getVehicleZoneAt(int, int, int);
    descriptor: (III)Lzombie/iso/zones/VehicleZone;

  public static int getCellMinX();
    descriptor: ()I

  public static int getCellMaxX();
    descriptor: ()I

  public static int getCellMinY();
    descriptor: ()I

  public static int getCellMaxY();
    descriptor: ()I

  public static java.lang.String replaceWith(java.lang.String, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

  public static long getTimestamp();
    descriptor: ()J

  public static long getTimestampMs();
    descriptor: ()J

  public static void forceSnowCheck();
    descriptor: ()V

  public static long getGametimeTimestamp();
    descriptor: ()J

  public static boolean canInviteFriends();
    descriptor: ()Z

  public static void inviteFriend(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static se.krka.kahlua.vm.KahluaTable getFriendsList();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static java.lang.Boolean getSteamModeActive();
    descriptor: ()Ljava/lang/Boolean;

  public static java.lang.Boolean getStreamModeActive();
    descriptor: ()Ljava/lang/Boolean;

  public static java.lang.Boolean getRemotePlayModeActive();
    descriptor: ()Ljava/lang/Boolean;

  public static boolean isValidSteamID(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static java.lang.String getCurrentUserSteamID();
    descriptor: ()Ljava/lang/String;

  public static java.lang.String getCurrentUserProfileName();
    descriptor: ()Ljava/lang/String;

  public static boolean getSteamScoreboard();
    descriptor: ()Z

  public static boolean isSteamOverlayEnabled();
    descriptor: ()Z

  public static void activateSteamOverlayToWorkshop();
    descriptor: ()V

  public static void activateSteamOverlayToWorkshopUser();
    descriptor: ()V

  public static void activateSteamOverlayToWorkshopItem(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void activateSteamOverlayToWebPage(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static java.lang.String getSteamProfileNameFromSteamID(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static zombie.core.textures.Texture getSteamAvatarFromSteamID(java.lang.String);
    descriptor: (Ljava/lang/String;)Lzombie/core/textures/Texture;

  public static java.lang.String getSteamIDFromUsername(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static void resetRegionFile();
    descriptor: ()V

  public static java.lang.String getSteamProfileNameFromUsername(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static zombie.core.textures.Texture getSteamAvatarFromUsername(java.lang.String);
    descriptor: (Ljava/lang/String;)Lzombie/core/textures/Texture;

  public static java.util.ArrayList<zombie.core.znet.SteamWorkshopItem> getSteamWorkshopStagedItems();
    descriptor: ()Ljava/util/ArrayList;

  public static java.util.ArrayList<java.lang.String> getSteamWorkshopItemIDs();
    descriptor: ()Ljava/util/ArrayList;

  public static java.util.ArrayList<zombie.gameStates.ChooseGameInfo$Mod> getSteamWorkshopItemMods(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/util/ArrayList;

  public static boolean isSteamRunningOnSteamDeck();
    descriptor: ()Z

  public static boolean showSteamGamepadTextInput(boolean, boolean, java.lang.String, int, java.lang.String);
    descriptor: (ZZLjava/lang/String;ILjava/lang/String;)Z

  public static boolean showSteamFloatingGamepadTextInput(boolean, int, int, int, int);
    descriptor: (ZIIII)Z

  public static boolean isFloatingGamepadTextInputVisible();
    descriptor: ()Z

  public static void sendPlayerStatsChange(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public static void sendPersonalColor(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public static void requestTrading(zombie.characters.IsoPlayer, zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/characters/IsoPlayer;)V

  public static void acceptTrading(zombie.characters.IsoPlayer, zombie.characters.IsoPlayer, boolean);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/characters/IsoPlayer;Z)V

  public static void requestMedicalCheck(zombie.characters.IsoPlayer, zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/characters/IsoPlayer;)V

  public static void acceptMedicalCheck(zombie.characters.IsoPlayer, zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/characters/IsoPlayer;)V

  public static void tradingUISendAddItem(zombie.characters.IsoPlayer, zombie.characters.IsoPlayer, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/characters/IsoPlayer;Lzombie/inventory/InventoryItem;)V

  public static void tradingUISendRemoveItem(zombie.characters.IsoPlayer, zombie.characters.IsoPlayer, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/characters/IsoPlayer;Lzombie/inventory/InventoryItem;)V

  public static void tradingUISendUpdateState(zombie.characters.IsoPlayer, zombie.characters.IsoPlayer, zombie.core.TradingState);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/characters/IsoPlayer;Lzombie/core/TradingState;)V

  public static void sendWarManagerUpdate(int, java.lang.String, zombie.network.WarManager$State);
    descriptor: (ILjava/lang/String;Lzombie/network/WarManager$State;)V

  public static java.lang.String getTwoLetters(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static boolean isPunctuation(char);
    descriptor: (C)Z

  private static int findBestSplitPoint(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)I

  public static se.krka.kahlua.vm.KahluaTable splitString(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)Lse/krka/kahlua/vm/KahluaTable;

  public static void querySteamWorkshopItemDetails(java.util.ArrayList<java.lang.String>, se.krka.kahlua.vm.LuaClosure, java.lang.Object);
    descriptor: (Ljava/util/ArrayList;Lse/krka/kahlua/vm/LuaClosure;Ljava/lang/Object;)V

  public static void connectToServerStateCallback(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static se.krka.kahlua.vm.KahluaTable getPublicServersList();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public static void steamRequestInternetServersList();
    descriptor: ()V

  public static void steamReleaseInternetServersRequest();
    descriptor: ()V

  public static int steamRequestInternetServersCount();
    descriptor: ()I

  public static zombie.network.Server steamGetInternetServerDetails(int);
    descriptor: (I)Lzombie/network/Server;

  public static boolean steamRequestServerRules(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)Z

  public static java.lang.String getHostByName(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static boolean steamRequestServerDetails(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)Z

  public static boolean isPublicServerListAllowed();
    descriptor: ()Z

  public static boolean isSteamServerBrowserEnabled();
    descriptor: ()Z

  public static void testSound();
    descriptor: ()V

  public static java.util.ArrayList<java.lang.String> getFMODEventPathList();
    descriptor: ()Ljava/util/ArrayList;

  public static void debugSetRoomType(java.lang.Double);
    descriptor: (Ljava/lang/Double;)V

  public static se.krka.kahlua.vm.KahluaTable copyTable(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaTable;

  public static se.krka.kahlua.vm.KahluaTable mergeTable(se.krka.kahlua.vm.KahluaTable...);
    descriptor: ([Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaTable;

  public static se.krka.kahlua.vm.KahluaTable copyTable(se.krka.kahlua.vm.KahluaTable, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaTable;

  public static void renderIsoCircle(float, float, float, float, int, int, float, float, float, float);
    descriptor: (FFFFIIFFFF)V

  public static void renderIsoRect(float, float, float, float, float, float, float, float, int);
    descriptor: (FFFFFFFFI)V

  public static void renderLine(float, float, float, float, float, float, float, float, float, float);
    descriptor: (FFFFFFFFFF)V

  public static void renderIsoLine(float, float, float, float, float, float, int, float, float, float, float);
    descriptor: (FFFFFFIFFFF)V

  public static void configureLighting(float);
    descriptor: (F)V

  public static void invalidateLighting();
    descriptor: ()V

  public static void testHelicopter();
    descriptor: ()V

  public static void endHelicopter();
    descriptor: ()V

  public static zombie.network.ServerSettingsManager getServerSettingsManager();
    descriptor: ()Lzombie/network/ServerSettingsManager;

  public static void rainConfig(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)V

  public static void sendSwitchSeat(zombie.vehicles.BaseVehicle, zombie.characters.IsoGameCharacter, int, int);
    descriptor: (Lzombie/vehicles/BaseVehicle;Lzombie/characters/IsoGameCharacter;II)V

  public static zombie.vehicles.BaseVehicle getVehicleById(int);
    descriptor: (I)Lzombie/vehicles/BaseVehicle;

  public static void removeVehicle(zombie.characters.IsoPlayer, zombie.vehicles.BaseVehicle);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/vehicles/BaseVehicle;)V

  public static void removeAllVehicles(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public void addBloodSplat(zombie.iso.IsoGridSquare, int);
    descriptor: (Lzombie/iso/IsoGridSquare;I)V

  public void addBloodSplat(zombie.iso.IsoGridSquare, int, float, float);
    descriptor: (Lzombie/iso/IsoGridSquare;IFF)V

  public static void addCarCrash();
    descriptor: ()V

  public static zombie.iso.objects.IsoDeadBody createRandomDeadBody(zombie.iso.IsoGridSquare, int);
    descriptor: (Lzombie/iso/IsoGridSquare;I)Lzombie/iso/objects/IsoDeadBody;

  public void addZombieSitting(int, int, int);
    descriptor: (III)V

  public void addZombiesEating(int, int, int, int, boolean);
    descriptor: (IIIIZ)V

  public java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInOutfitArea(int, int, int, int, int, int, java.lang.String, java.lang.Integer);
    descriptor: (IIIIIILjava/lang/String;Ljava/lang/Integer;)Ljava/util/ArrayList;

  public static java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInOutfit(int, int, int, int, java.lang.String, java.lang.Integer);
    descriptor: (IIIILjava/lang/String;Ljava/lang/Integer;)Ljava/util/ArrayList;

  public static java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInOutfit(int, int, int, int, java.lang.String, java.lang.Integer, boolean, boolean, boolean, boolean, boolean, boolean, float);
    descriptor: (IIIILjava/lang/String;Ljava/lang/Integer;ZZZZZZF)Ljava/util/ArrayList;

  public static java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInOutfit(int, int, int, int, java.lang.String, java.lang.Integer, boolean, boolean, boolean, boolean, boolean, boolean, float, boolean);
    descriptor: (IIIILjava/lang/String;Ljava/lang/Integer;ZZZZZZFZ)Ljava/util/ArrayList;

  public static java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInOutfit(int, int, int, int, java.lang.String, java.lang.Integer, boolean, boolean, boolean, boolean, boolean, boolean, float, boolean, float);
    descriptor: (IIIILjava/lang/String;Ljava/lang/Integer;ZZZZZZFZF)Ljava/util/ArrayList;

  public static java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInOutfit(int, int, int, int, java.lang.String, java.lang.Integer, boolean, boolean, boolean, boolean, boolean, boolean, float, boolean, float, boolean);
    descriptor: (IIIILjava/lang/String;Ljava/lang/Integer;ZZZZZZFZFZ)Ljava/util/ArrayList;

  public static java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInOutfit(int, int, int, int, java.lang.String, java.lang.Integer, boolean, boolean, boolean, boolean, boolean, boolean, float, boolean, float, boolean, boolean);
    descriptor: (IIIILjava/lang/String;Ljava/lang/Integer;ZZZZZZFZFZZ)Ljava/util/ArrayList;

  public java.util.ArrayList<zombie.characters.IsoZombie> addZombiesInBuilding(zombie.iso.BuildingDef, int, java.lang.String, zombie.iso.RoomDef, java.lang.Integer);
    descriptor: (Lzombie/iso/BuildingDef;ILjava/lang/String;Lzombie/iso/RoomDef;Ljava/lang/Integer;)Ljava/util/ArrayList;

  public static zombie.vehicles.BaseVehicle addVehicleDebug(java.lang.String, zombie.iso.IsoDirections, java.lang.Integer, zombie.iso.IsoGridSquare);
    descriptor: (Ljava/lang/String;Lzombie/iso/IsoDirections;Ljava/lang/Integer;Lzombie/iso/IsoGridSquare;)Lzombie/vehicles/BaseVehicle;

  public static zombie.vehicles.BaseVehicle addVehicle(java.lang.String, int, int, int);
    descriptor: (Ljava/lang/String;III)Lzombie/vehicles/BaseVehicle;

  public static void attachTrailerToPlayerVehicle(int);
    descriptor: (I)V

  public static java.lang.String getKeyName(int);
    descriptor: (I)Ljava/lang/String;

  public static int getKeyCode(java.lang.String);
    descriptor: (Ljava/lang/String;)I

  public static void queueCharEvent(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void queueKeyEvent(int);
    descriptor: (I)V

  public static void addAllVehicles();
    descriptor: ()V

  public static void addAllBurntVehicles();
    descriptor: ()V

  public static void addAllSmashedVehicles();
    descriptor: ()V

  public static void addAllVehicles(java.util.function.Predicate<zombie.scripting.objects.VehicleScript>);
    descriptor: (Ljava/util/function/Predicate;)V

  public static zombie.vehicles.BaseVehicle addPhysicsObject();
    descriptor: ()Lzombie/vehicles/BaseVehicle;

  public static void toggleVehicleRenderToTexture();
    descriptor: ()V

  public static void reloadSoundFiles();
    descriptor: ()V

  public static zombie.gameStates.AnimationViewerState getAnimationViewerState();
    descriptor: ()Lzombie/gameStates/AnimationViewerState;

  public static zombie.gameStates.AttachmentEditorState getAttachmentEditorState();
    descriptor: ()Lzombie/gameStates/AttachmentEditorState;

  public static zombie.vehicles.EditVehicleState getEditVehicleState();
    descriptor: ()Lzombie/vehicles/EditVehicleState;

  public static zombie.gameStates.SpriteModelEditorState getSpriteModelEditorState();
    descriptor: ()Lzombie/gameStates/SpriteModelEditorState;

  public static void showAnimationViewer();
    descriptor: ()V

  public static void showAttachmentEditor();
    descriptor: ()V

  public static void showChunkDebugger();
    descriptor: ()V

  public static zombie.gameStates.TileGeometryState getTileGeometryState();
    descriptor: ()Lzombie/gameStates/TileGeometryState;

  public static void showGlobalObjectDebugger();
    descriptor: ()V

  public static void showSeamEditor();
    descriptor: ()V

  public static zombie.gameStates.SeamEditorState getSeamEditorState();
    descriptor: ()Lzombie/gameStates/SeamEditorState;

  public static void showSpriteModelEditor();
    descriptor: ()V

  public static void showVehicleEditor(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void showWorldMapEditor(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void reloadVehicles();
    descriptor: ()V

  public static void reloadEngineRPM();
    descriptor: ()V

  public static void reloadXui();
    descriptor: ()V

  public static void reloadScripts(zombie.scripting.ScriptType);
    descriptor: (Lzombie/scripting/ScriptType;)V

  public static void reloadEntityScripts();
    descriptor: ()V

  public static void reloadEntitiesDebug();
    descriptor: ()V

  public static void reloadEntityDebug(zombie.entity.GameEntity);
    descriptor: (Lzombie/entity/GameEntity;)V

  public static void reloadEntityFromScriptDebug(zombie.entity.GameEntity);
    descriptor: (Lzombie/entity/GameEntity;)V

  public static java.util.ArrayList<zombie.entity.GameEntity> getIsoEntitiesDebug();
    descriptor: ()Ljava/util/ArrayList;

  public static java.lang.String proceedPM(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static void processSayMessage(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void processGeneralMessage(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void processShoutMessage(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void ProceedFactionMessage(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void ProcessSafehouseMessage(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void ProcessAdminChatMessage(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void showWrongChatTabMessage(int, int, java.lang.String);
    descriptor: (IILjava/lang/String;)V

  public static void focusOnTab(java.lang.Short);
    descriptor: (Ljava/lang/Short;)V

  public static void updateChatSettings(java.lang.String, boolean, boolean);
    descriptor: (Ljava/lang/String;ZZ)V

  public static java.lang.Boolean checkPlayerCanUseChat(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/Boolean;

  public static void reloadVehicleTextures(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void useStaticErosionRand(boolean);
    descriptor: (Z)V

  public static zombie.iso.weather.ClimateManager getClimateManager();
    descriptor: ()Lzombie/iso/weather/ClimateManager;

  public static zombie.iso.weather.ClimateMoon getClimateMoon();
    descriptor: ()Lzombie/iso/weather/ClimateMoon;

  public static zombie.iso.WorldMarkers getWorldMarkers();
    descriptor: ()Lzombie/iso/WorldMarkers;

  public static zombie.iso.IsoMarkers getIsoMarkers();
    descriptor: ()Lzombie/iso/IsoMarkers;

  public static zombie.erosion.ErosionMain getErosion();
    descriptor: ()Lzombie/erosion/ErosionMain;

  public static java.util.ArrayList<java.lang.String> getAllOutfits(boolean);
    descriptor: (Z)Ljava/util/ArrayList;

  public static java.util.ArrayList<java.lang.String> getAllVehicles();
    descriptor: ()Ljava/util/ArrayList;

  public static java.util.ArrayList<java.lang.String> getAllHairStyles(boolean);
    descriptor: (Z)Ljava/util/ArrayList;

  public static zombie.core.skinnedmodel.population.HairStyles getHairStylesInstance();
    descriptor: ()Lzombie/core/skinnedmodel/population/HairStyles;

  public static zombie.core.skinnedmodel.population.BeardStyles getBeardStylesInstance();
    descriptor: ()Lzombie/core/skinnedmodel/population/BeardStyles;

  public static java.util.ArrayList<java.lang.String> getAllBeardStyles();
    descriptor: ()Ljava/util/ArrayList;

  public static zombie.core.skinnedmodel.population.VoiceStyles getVoiceStylesInstance();
    descriptor: ()Lzombie/core/skinnedmodel/population/VoiceStyles;

  public static java.util.ArrayList<zombie.core.skinnedmodel.population.VoiceStyle> getAllVoiceStyles();
    descriptor: ()Ljava/util/ArrayList;

  public static se.krka.kahlua.vm.KahluaTable getAllItemsForBodyLocation(java.lang.String);
    descriptor: (Ljava/lang/String;)Lse/krka/kahlua/vm/KahluaTable;

  public static java.util.ArrayList<java.lang.String> getAllDecalNamesForItem(zombie.inventory.InventoryItem);
    descriptor: (Lzombie/inventory/InventoryItem;)Ljava/util/ArrayList;

  public void screenZoomIn();
    descriptor: ()V

  public void screenZoomOut();
    descriptor: ()V

  public void addSound(zombie.iso.IsoObject, int, int, int, int, int);
    descriptor: (Lzombie/iso/IsoObject;IIIII)V

  public void sendPlaySound(java.lang.String, boolean, zombie.iso.IsoMovingObject);
    descriptor: (Ljava/lang/String;ZLzombie/iso/IsoMovingObject;)V

  public void sendIconFound(zombie.characters.IsoPlayer, java.lang.String, float);
    descriptor: (Lzombie/characters/IsoPlayer;Ljava/lang/String;F)V

  public void sendForageRequestZone(zombie.characters.IsoPlayer, java.lang.String);
    descriptor: (Lzombie/characters/IsoPlayer;Ljava/lang/String;)V

  public void sendForagePool(zombie.characters.IsoPlayer, java.lang.String, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lzombie/characters/IsoPlayer;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)V

  public void sendForageSpot(zombie.characters.IsoPlayer, java.lang.String);
    descriptor: (Lzombie/characters/IsoPlayer;Ljava/lang/String;)V

  public int getLoosingXpValue();
    descriptor: ()I

  public int getLoosingXpTick(java.lang.Object);
    descriptor: (Ljava/lang/Object;)I

  public void addXpNoMultiplier(zombie.characters.IsoPlayer, zombie.characters.skills.PerkFactory$Perk, float);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/characters/skills/PerkFactory$Perk;F)V

  public void addXp(zombie.characters.IsoPlayer, zombie.characters.skills.PerkFactory$Perk, float);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/characters/skills/PerkFactory$Perk;F)V

  public void addXpMultiplier(zombie.characters.IsoPlayer, zombie.characters.skills.PerkFactory$Perk, float, int, int);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/characters/skills/PerkFactory$Perk;FII)V

  public void syncBodyPart(zombie.characters.BodyDamage.BodyPart, long);
    descriptor: (Lzombie/characters/BodyDamage/BodyPart;J)V

  public void syncPlayerStats(zombie.characters.IsoPlayer, int);
    descriptor: (Lzombie/characters/IsoPlayer;I)V

  public void sendPlayerStat(zombie.characters.IsoPlayer, zombie.characters.CharacterStat);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/characters/CharacterStat;)V

  public void sendPlayerNutrition(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public void SyncXp(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public java.lang.String checkServerName(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public void Render3DItem(zombie.inventory.InventoryItem, zombie.iso.IsoGridSquare, float, float, float, float);
    descriptor: (Lzombie/inventory/InventoryItem;Lzombie/iso/IsoGridSquare;FFFF)V

  public zombie.iso.ContainerOverlays getContainerOverlays();
    descriptor: ()Lzombie/iso/ContainerOverlays;

  public zombie.iso.TileOverlays getTileOverlays();
    descriptor: ()Lzombie/iso/TileOverlays;

  public void NewMapBinaryFile(java.lang.String) throws java.io.IOException;
    descriptor: (Ljava/lang/String;)V

  public java.lang.Double getAverageFSP();
    descriptor: ()Ljava/lang/Double;

  public long getCPUTime();
    descriptor: ()J

  public long getGPUTime();
    descriptor: ()J

  public long getCPUWait();
    descriptor: ()J

  public long getGPUWait();
    descriptor: ()J

  public int getServerFPS();
    descriptor: ()I

  public static byte createItemTransaction(zombie.characters.IsoPlayer, se.krka.kahlua.j2se.KahluaTableImpl, zombie.inventory.ItemContainer, zombie.inventory.ItemContainer);
    descriptor: (Lzombie/characters/IsoPlayer;Lse/krka/kahlua/j2se/KahluaTableImpl;Lzombie/inventory/ItemContainer;Lzombie/inventory/ItemContainer;)B

  private static java.util.List<zombie.inventory.InventoryItem> extractItems(se.krka.kahlua.j2se.KahluaTableImpl);
    descriptor: (Lse/krka/kahlua/j2se/KahluaTableImpl;)Ljava/util/List;

  public static void removeItemTransaction(byte, boolean);
    descriptor: (BZ)V

  public static boolean isItemTransactionConsistent(zombie.inventory.InventoryItem, zombie.inventory.ItemContainer, zombie.inventory.ItemContainer, java.lang.String, zombie.characters.IsoPlayer);
    descriptor: (Lzombie/inventory/InventoryItem;Lzombie/inventory/ItemContainer;Lzombie/inventory/ItemContainer;Ljava/lang/String;Lzombie/characters/IsoPlayer;)Z

  public static boolean isItemTransactionDone(byte);
    descriptor: (B)Z

  public static boolean isItemTransactionRejected(byte);
    descriptor: (B)Z

  public static int getItemTransactionDuration(byte);
    descriptor: (B)I

  public static boolean isActionDone(zombie.characters.IsoPlayer, byte);
    descriptor: (Lzombie/characters/IsoPlayer;B)Z

  public static boolean isActionRejected(zombie.characters.IsoPlayer, byte);
    descriptor: (Lzombie/characters/IsoPlayer;B)Z

  public static int getActionDuration(zombie.characters.IsoPlayer, byte);
    descriptor: (Lzombie/characters/IsoPlayer;B)I

  public static void removeAction(zombie.characters.IsoPlayer, byte, boolean);
    descriptor: (Lzombie/characters/IsoPlayer;BZ)V

  public static void emulateAnimEvent(zombie.core.NetTimedAction, long, java.lang.String, java.lang.String);
    descriptor: (Lzombie/core/NetTimedAction;JLjava/lang/String;Ljava/lang/String;)V

  public static void emulateAnimEventOnce(zombie.core.NetTimedAction, long, java.lang.String, java.lang.String);
    descriptor: (Lzombie/core/NetTimedAction;JLjava/lang/String;Ljava/lang/String;)V

  public static boolean detectBadWords(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static int getMinUsernameLength();
    descriptor: ()I

  public static int getMaxUsernameLength();
    descriptor: ()I

  public static boolean profanityFilterCheck(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static void showDebugInfoInChat(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static byte createBuildAction(zombie.characters.IsoPlayer, float, float, float, boolean, java.lang.String, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lzombie/characters/IsoPlayer;FFFZLjava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)B

  public static byte startFishingAction(zombie.characters.IsoPlayer, zombie.inventory.InventoryItem, zombie.iso.IsoGridSquare, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/inventory/InventoryItem;Lzombie/iso/IsoGridSquare;Lse/krka/kahlua/vm/KahluaTable;)B

  public static void syncItemActivated(zombie.characters.IsoPlayer, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/inventory/InventoryItem;)V

  public void syncItemModData(zombie.characters.IsoPlayer, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/inventory/InventoryItem;)V

  public void syncItemFields(zombie.characters.IsoPlayer, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/inventory/InventoryItem;)V

  public void syncHandWeaponFields(zombie.characters.IsoPlayer, zombie.inventory.types.HandWeapon);
    descriptor: (Lzombie/characters/IsoPlayer;Lzombie/inventory/types/HandWeapon;)V

  public zombie.inventory.InventoryItem getPickedUpFish(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)Lzombie/inventory/InventoryItem;

  public static void sendAddItemToContainer(zombie.inventory.ItemContainer, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/inventory/ItemContainer;Lzombie/inventory/InventoryItem;)V

  public static void sendAddObjectToMap(zombie.iso.IsoGridSquare, java.lang.String);
    descriptor: (Lzombie/iso/IsoGridSquare;Ljava/lang/String;)V

  public static void sendAddItemsToContainer(zombie.inventory.ItemContainer, java.util.ArrayList<zombie.inventory.InventoryItem>);
    descriptor: (Lzombie/inventory/ItemContainer;Ljava/util/ArrayList;)V

  public static void sendAttachedItem(zombie.characters.IsoGameCharacter, java.lang.String, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/characters/IsoGameCharacter;Ljava/lang/String;Lzombie/inventory/InventoryItem;)V

  public static void sendReplaceItemInContainer(zombie.inventory.ItemContainer, zombie.inventory.InventoryItem, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/inventory/ItemContainer;Lzombie/inventory/InventoryItem;Lzombie/inventory/InventoryItem;)V

  public static void sendRemoveItemFromContainer(zombie.inventory.ItemContainer, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/inventory/ItemContainer;Lzombie/inventory/InventoryItem;)V

  public static void sendRemoveItemsFromContainer(zombie.inventory.ItemContainer, java.util.ArrayList<zombie.inventory.InventoryItem>);
    descriptor: (Lzombie/inventory/ItemContainer;Ljava/util/ArrayList;)V

  public static void replaceItemInContainer(zombie.inventory.ItemContainer, zombie.inventory.InventoryItem, zombie.inventory.InventoryItem);
    descriptor: (Lzombie/inventory/ItemContainer;Lzombie/inventory/InventoryItem;Lzombie/inventory/InventoryItem;)V

  public static void log(zombie.debug.DebugType, java.lang.String);
    descriptor: (Lzombie/debug/DebugType;Ljava/lang/String;)V

  public static void teleportPlayers(zombie.characters.IsoPlayer);
    descriptor: (Lzombie/characters/IsoPlayer;)V

  public static void checkModsNeedUpdate(zombie.core.raknet.UdpConnection);
    descriptor: (Lzombie/core/raknet/UdpConnection;)V

  public static zombie.iso.SearchMode getSearchMode();
    descriptor: ()Lzombie/iso/SearchMode;

  public static void transmitBigWaterSplash(int, int, float, float);
    descriptor: (IIFF)V

  public static void addAreaHighlight(int, int, int, int, int, float, float, float, float);
    descriptor: (IIIIIFFFF)V

  public static void addAreaHighlightForPlayer(int, int, int, int, int, int, float, float, float, float);
    descriptor: (IIIIIIFFFF)V

  public static void configRoomFade(float, float);
    descriptor: (FF)V

  public static void timSort(se.krka.kahlua.vm.KahluaTable, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)V

  public static java.lang.Object javaListRemoveAt(java.util.List<?>, int);
    descriptor: (Ljava/util/List;I)Ljava/lang/Object;

  public static void sendDebugStory(zombie.iso.IsoGridSquare, int, java.lang.String);
    descriptor: (Lzombie/iso/IsoGridSquare;ILjava/lang/String;)V

  public static void displayLUATable(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V

  public static void showTimers(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void showTimersTotal(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void resetTimers(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static void getTimerKept(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)V

  public static java.util.List<zombie.characters.CheatType> getCheatTypes();
    descriptor: ()Ljava/util/List;

  public static java.util.List<zombie.worldMap.streets.WorldMapStreet> getStreets(zombie.worldMap.streets.WorldMapStreets);
    descriptor: (Lzombie/worldMap/streets/WorldMapStreets;)Ljava/util/List;

  private static int lambda$getAllVoiceStyles$0(zombie.core.skinnedmodel.population.VoiceStyle, zombie.core.skinnedmodel.population.VoiceStyle);
    descriptor: (Lzombie/core/skinnedmodel/population/VoiceStyle;Lzombie/core/skinnedmodel/population/VoiceStyle;)I

  private static int lambda$getAllBeardStyles$0(zombie.core.skinnedmodel.population.BeardStyle, zombie.core.skinnedmodel.population.BeardStyle);
    descriptor: (Lzombie/core/skinnedmodel/population/BeardStyle;Lzombie/core/skinnedmodel/population/BeardStyle;)I

  private static int lambda$getAllHairStyles$0(zombie.core.skinnedmodel.population.HairStyle, zombie.core.skinnedmodel.population.HairStyle);
    descriptor: (Lzombie/core/skinnedmodel/population/HairStyle;Lzombie/core/skinnedmodel/population/HairStyle;)I

  private static boolean lambda$addAllSmashedVehicles$0(zombie.scripting.objects.VehicleScript);
    descriptor: (Lzombie/scripting/objects/VehicleScript;)Z

  private static boolean lambda$addAllBurntVehicles$0(zombie.scripting.objects.VehicleScript);
    descriptor: (Lzombie/scripting/objects/VehicleScript;)Z

  private static boolean lambda$addAllVehicles$0(zombie.scripting.objects.VehicleScript);
    descriptor: (Lzombie/scripting/objects/VehicleScript;)Z

  private static void lambda$queueKeyEvent$0(int);
    descriptor: (I)V

  private static void lambda$queueCharEvent$0(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  private static boolean lambda$deleteSavefileFilesMatchingInSubdirectories$1(java.nio.file.Path) throws java.io.IOException;
    descriptor: (Ljava/nio/file/Path;)Z

  private static boolean lambda$deleteSavefileFilesMatchingInSubdirectories$0(java.lang.String, java.nio.file.Path) throws java.io.IOException;
    descriptor: (Ljava/lang/String;Ljava/nio/file/Path;)Z

  private static boolean lambda$deleteSavefileFilesMatching$0(java.lang.String, java.nio.file.Path) throws java.io.IOException;
    descriptor: (Ljava/lang/String;Ljava/nio/file/Path;)Z

  private static java.lang.String[] lambda$getSaveName$0(int);
    descriptor: (I)[Ljava/lang/String;

  static {};
    descriptor: ()V
}

```

## Appendix C — Kahlua class signatures

```text
===== org.luaj.kahluafork.compiler.BlockCnt =====
Compiled from "BlockCnt.java"
public final class org.luaj.kahluafork.compiler.BlockCnt {
  org.luaj.kahluafork.compiler.BlockCnt previous;
    descriptor: Lorg/luaj/kahluafork/compiler/BlockCnt;
  int breaklist;
    descriptor: I
  int nactvar;
    descriptor: I
  boolean upval;
    descriptor: Z
  boolean isbreakable;
    descriptor: Z
  public org.luaj.kahluafork.compiler.BlockCnt();
    descriptor: ()V
}

===== org.luaj.kahluafork.compiler.ConsControl =====
Compiled from "ConsControl.java"
public final class org.luaj.kahluafork.compiler.ConsControl {
  org.luaj.kahluafork.compiler.ExpDesc v;
    descriptor: Lorg/luaj/kahluafork/compiler/ExpDesc;
  org.luaj.kahluafork.compiler.ExpDesc t;
    descriptor: Lorg/luaj/kahluafork/compiler/ExpDesc;
  int nh;
    descriptor: I
  int na;
    descriptor: I
  int tostore;
    descriptor: I
  public org.luaj.kahluafork.compiler.ConsControl();
    descriptor: ()V
}

===== org.luaj.kahluafork.compiler.ExpDesc =====
Compiled from "ExpDesc.java"
public final class org.luaj.kahluafork.compiler.ExpDesc {
  int k;
    descriptor: I
  int info;
    descriptor: I
  int aux;
    descriptor: I
  private double nval;
    descriptor: D
  private boolean hasNval;
    descriptor: Z
  int t;
    descriptor: I
  int f;
    descriptor: I
  public org.luaj.kahluafork.compiler.ExpDesc();
    descriptor: ()V

  public void setNval(double);
    descriptor: (D)V

  public double nval();
    descriptor: ()D

  void init(int, int);
    descriptor: (II)V

  boolean hasjumps();
    descriptor: ()Z

  boolean isnumeral();
    descriptor: ()Z

  public void setvalue(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V
}

===== org.luaj.kahluafork.compiler.FuncState =====
Compiled from "FuncState.java"
public final class org.luaj.kahluafork.compiler.FuncState {
  private static final java.lang.Object NULL_OBJECT;
    descriptor: Ljava/lang/Object;
  public java.lang.String[] locvars;
    descriptor: [Ljava/lang/String;
  public java.lang.String[] upvalues;
    descriptor: [Ljava/lang/String;
  public int linedefined;
    descriptor: I
  public int lastlinedefined;
    descriptor: I
  public int isVararg;
    descriptor: I
  se.krka.kahlua.vm.Prototype f;
    descriptor: Lse/krka/kahlua/vm/Prototype;
  java.util.Hashtable<java.lang.Object, java.lang.Integer> htable;
    descriptor: Ljava/util/Hashtable;
  org.luaj.kahluafork.compiler.FuncState prev;
    descriptor: Lorg/luaj/kahluafork/compiler/FuncState;
  org.luaj.kahluafork.compiler.LexState ls;
    descriptor: Lorg/luaj/kahluafork/compiler/LexState;
  org.luaj.kahluafork.compiler.BlockCnt bl;
    descriptor: Lorg/luaj/kahluafork/compiler/BlockCnt;
  int pc;
    descriptor: I
  int lasttarget;
    descriptor: I
  int jpc;
    descriptor: I
  int freereg;
    descriptor: I
  int nk;
    descriptor: I
  int np;
    descriptor: I
  int nlocvars;
    descriptor: I
  int nactvar;
    descriptor: I
  int[] upvaluesK;
    descriptor: [I
  int[] upvaluesInfo;
    descriptor: [I
  short[] actvar;
    descriptor: [S
  int[] actvarline;
    descriptor: [I
  int nactvarline;
    descriptor: I
  public static java.lang.String currentFile;
    descriptor: Ljava/lang/String;
  public static java.lang.String currentfullFile;
    descriptor: Ljava/lang/String;
  public static final int MAXSTACK;
    descriptor: I
  static final int LUAI_MAXUPVALUES;
    descriptor: I
  static final int LUAI_MAXVARS;
    descriptor: I
  static final int OpArgN;
    descriptor: I
  static final int OpArgU;
    descriptor: I
  static final int OpArgR;
    descriptor: I
  static final int OpArgK;
    descriptor: I
  public static final int LUA_MULTRET;
    descriptor: I
  public static final int VARARG_HASARG;
    descriptor: I
  public static final int VARARG_ISVARARG;
    descriptor: I
  public static final int VARARG_NEEDSARG;
    descriptor: I
  public static final int iABC;
    descriptor: I
  public static final int iABx;
    descriptor: I
  public static final int iAsBx;
    descriptor: I
  public static final int SIZE_C;
    descriptor: I
  public static final int SIZE_B;
    descriptor: I
  public static final int SIZE_Bx;
    descriptor: I
  public static final int SIZE_A;
    descriptor: I
  public static final int SIZE_OP;
    descriptor: I
  public static final int POS_OP;
    descriptor: I
  public static final int POS_A;
    descriptor: I
  public static final int POS_C;
    descriptor: I
  public static final int POS_B;
    descriptor: I
  public static final int POS_Bx;
    descriptor: I
  public static final int MAX_OP;
    descriptor: I
  public static final int MAXARG_A;
    descriptor: I
  public static final int MAXARG_B;
    descriptor: I
  public static final int MAXARG_C;
    descriptor: I
  public static final int MAXARG_Bx;
    descriptor: I
  public static final int MAXARG_sBx;
    descriptor: I
  public static final int MASK_OP;
    descriptor: I
  public static final int MASK_A;
    descriptor: I
  public static final int MASK_B;
    descriptor: I
  public static final int MASK_C;
    descriptor: I
  public static final int MASK_Bx;
    descriptor: I
  public static final int MASK_NOT_OP;
    descriptor: I
  public static final int MASK_NOT_A;
    descriptor: I
  public static final int MASK_NOT_B;
    descriptor: I
  public static final int MASK_NOT_C;
    descriptor: I
  public static final int MASK_NOT_Bx;
    descriptor: I
  public static final int BITRK;
    descriptor: I
  public static final int MAXINDEXRK;
    descriptor: I
  public static final int NO_REG;
    descriptor: I
  public static final int OP_MOVE;
    descriptor: I
  public static final int OP_LOADK;
    descriptor: I
  public static final int OP_LOADBOOL;
    descriptor: I
  public static final int OP_LOADNIL;
    descriptor: I
  public static final int OP_GETUPVAL;
    descriptor: I
  public static final int OP_GETGLOBAL;
    descriptor: I
  public static final int OP_GETTABLE;
    descriptor: I
  public static final int OP_SETGLOBAL;
    descriptor: I
  public static final int OP_SETUPVAL;
    descriptor: I
  public static final int OP_SETTABLE;
    descriptor: I
  public static final int OP_NEWTABLE;
    descriptor: I
  public static final int OP_SELF;
    descriptor: I
  public static final int OP_ADD;
    descriptor: I
  public static final int OP_SUB;
    descriptor: I
  public static final int OP_MUL;
    descriptor: I
  public static final int OP_DIV;
    descriptor: I
  public static final int OP_MOD;
    descriptor: I
  public static final int OP_POW;
    descriptor: I
  public static final int OP_UNM;
    descriptor: I
  public static final int OP_NOT;
    descriptor: I
  public static final int OP_LEN;
    descriptor: I
  public static final int OP_CONCAT;
    descriptor: I
  public static final int OP_JMP;
    descriptor: I
  public static final int OP_EQ;
    descriptor: I
  public static final int OP_LT;
    descriptor: I
  public static final int OP_LE;
    descriptor: I
  public static final int OP_TEST;
    descriptor: I
  public static final int OP_TESTSET;
    descriptor: I
  public static final int OP_CALL;
    descriptor: I
  public static final int OP_TAILCALL;
    descriptor: I
  public static final int OP_RETURN;
    descriptor: I
  public static final int OP_FORLOOP;
    descriptor: I
  public static final int OP_FORPREP;
    descriptor: I
  public static final int OP_TFORLOOP;
    descriptor: I
  public static final int OP_SETLIST;
    descriptor: I
  public static final int OP_CLOSE;
    descriptor: I
  public static final int OP_CLOSURE;
    descriptor: I
  public static final int OP_VARARG;
    descriptor: I
  public static final int NUM_OPCODES;
    descriptor: I
  public static final int[] luaP_opmodes;
    descriptor: [I
  public static final int LFIELDS_PER_FLUSH;
    descriptor: I
  org.luaj.kahluafork.compiler.FuncState(org.luaj.kahluafork.compiler.LexState);
    descriptor: (Lorg/luaj/kahluafork/compiler/LexState;)V

  org.luaj.kahluafork.compiler.FuncState(org.luaj.kahluafork.compiler.LexState, java.lang.String);
    descriptor: (Lorg/luaj/kahluafork/compiler/LexState;Ljava/lang/String;)V

  org.luaj.kahluafork.compiler.InstructionPtr getcodePtr(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)Lorg/luaj/kahluafork/compiler/InstructionPtr;

  int getcode(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)I

  int codeAsBx(int, int, int);
    descriptor: (III)I

  void setmultret(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  java.lang.String getlocvar(int);
    descriptor: (I)Ljava/lang/String;

  void checklimit(int, int, java.lang.String);
    descriptor: (IILjava/lang/String;)V

  void errorlimit(int, java.lang.String);
    descriptor: (ILjava/lang/String;)V

  int indexupvalue(java.lang.String, org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Ljava/lang/String;Lorg/luaj/kahluafork/compiler/ExpDesc;)I

  int searchvar(java.lang.String);
    descriptor: (Ljava/lang/String;)I

  void markupval(int);
    descriptor: (I)V

  int singlevaraux(java.lang.String, org.luaj.kahluafork.compiler.ExpDesc, int);
    descriptor: (Ljava/lang/String;Lorg/luaj/kahluafork/compiler/ExpDesc;I)I

  void enterblock(org.luaj.kahluafork.compiler.BlockCnt, boolean);
    descriptor: (Lorg/luaj/kahluafork/compiler/BlockCnt;Z)V

  void leaveblock();
    descriptor: ()V

  void closelistfield(org.luaj.kahluafork.compiler.ConsControl);
    descriptor: (Lorg/luaj/kahluafork/compiler/ConsControl;)V

  boolean hasmultret(int);
    descriptor: (I)Z

  void lastlistfield(org.luaj.kahluafork.compiler.ConsControl);
    descriptor: (Lorg/luaj/kahluafork/compiler/ConsControl;)V

  void nil(int, int);
    descriptor: (II)V

  int jump();
    descriptor: ()I

  void ret(int, int);
    descriptor: (II)V

  int condjump(int, int, int, int);
    descriptor: (IIII)I

  void fixjump(int, int);
    descriptor: (II)V

  int getlabel();
    descriptor: ()I

  int getjump(int);
    descriptor: (I)I

  org.luaj.kahluafork.compiler.InstructionPtr getjumpcontrol(int);
    descriptor: (I)Lorg/luaj/kahluafork/compiler/InstructionPtr;

  boolean need_value(int);
    descriptor: (I)Z

  boolean patchtestreg(int, int);
    descriptor: (II)Z

  void removevalues(int);
    descriptor: (I)V

  void patchlistaux(int, int, int, int);
    descriptor: (IIII)V

  void dischargejpc();
    descriptor: ()V

  void patchlist(int, int);
    descriptor: (II)V

  void patchtohere(int);
    descriptor: (I)V

  int concat(int, int);
    descriptor: (II)I

  void checkstack(int);
    descriptor: (I)V

  void reserveregs(int);
    descriptor: (I)V

  void freereg(int);
    descriptor: (I)V

  void freeexp(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  int addk(java.lang.Object);
    descriptor: (Ljava/lang/Object;)I

  int stringK(java.lang.String);
    descriptor: (Ljava/lang/String;)I

  int numberK(double);
    descriptor: (D)I

  int boolK(boolean);
    descriptor: (Z)I

  int nilK();
    descriptor: ()I

  void setreturns(org.luaj.kahluafork.compiler.ExpDesc, int);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;I)V

  void setoneret(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void dischargevars(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  int code_label(int, int, int);
    descriptor: (III)I

  void discharge2reg(org.luaj.kahluafork.compiler.ExpDesc, int);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;I)V

  void discharge2anyreg(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void exp2reg(org.luaj.kahluafork.compiler.ExpDesc, int);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;I)V

  void exp2nextreg(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  int exp2anyreg(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)I

  void exp2val(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  int exp2RK(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)I

  void storevar(org.luaj.kahluafork.compiler.ExpDesc, org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void self(org.luaj.kahluafork.compiler.ExpDesc, org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void invertjump(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  int jumponcond(org.luaj.kahluafork.compiler.ExpDesc, int);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;I)I

  void goiftrue(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void goiffalse(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void codenot(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void indexed(org.luaj.kahluafork.compiler.ExpDesc, org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  boolean constfolding(int, org.luaj.kahluafork.compiler.ExpDesc, org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (ILorg/luaj/kahluafork/compiler/ExpDesc;Lorg/luaj/kahluafork/compiler/ExpDesc;)Z

  void codearith(int, org.luaj.kahluafork.compiler.ExpDesc, org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (ILorg/luaj/kahluafork/compiler/ExpDesc;Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void codecomp(int, int, org.luaj.kahluafork.compiler.ExpDesc, org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (IILorg/luaj/kahluafork/compiler/ExpDesc;Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void prefix(int, org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (ILorg/luaj/kahluafork/compiler/ExpDesc;)V

  void infix(int, org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (ILorg/luaj/kahluafork/compiler/ExpDesc;)V

  void posfix(int, org.luaj.kahluafork.compiler.ExpDesc, org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (ILorg/luaj/kahluafork/compiler/ExpDesc;Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void fixline(int);
    descriptor: (I)V

  int code(int, int);
    descriptor: (II)I

  int codeABC(int, int, int, int);
    descriptor: (IIII)I

  int codeABx(int, int, int);
    descriptor: (III)I

  void setlist(int, int, int);
    descriptor: (III)V

  protected static void _assert(boolean);
    descriptor: (Z)V

  static void SET_OPCODE(org.luaj.kahluafork.compiler.InstructionPtr, int);
    descriptor: (Lorg/luaj/kahluafork/compiler/InstructionPtr;I)V

  static void SETARG_A(org.luaj.kahluafork.compiler.InstructionPtr, int);
    descriptor: (Lorg/luaj/kahluafork/compiler/InstructionPtr;I)V

  static void SETARG_B(org.luaj.kahluafork.compiler.InstructionPtr, int);
    descriptor: (Lorg/luaj/kahluafork/compiler/InstructionPtr;I)V

  static void SETARG_C(org.luaj.kahluafork.compiler.InstructionPtr, int);
    descriptor: (Lorg/luaj/kahluafork/compiler/InstructionPtr;I)V

  static void SETARG_Bx(org.luaj.kahluafork.compiler.InstructionPtr, int);
    descriptor: (Lorg/luaj/kahluafork/compiler/InstructionPtr;I)V

  static void SETARG_sBx(org.luaj.kahluafork.compiler.InstructionPtr, int);
    descriptor: (Lorg/luaj/kahluafork/compiler/InstructionPtr;I)V

  static int CREATE_ABC(int, int, int, int);
    descriptor: (IIII)I

  static int CREATE_ABx(int, int, int);
    descriptor: (III)I

  static java.lang.Object[] realloc(java.lang.Object[], int);
    descriptor: ([Ljava/lang/Object;I)[Ljava/lang/Object;

  static java.lang.String[] realloc(java.lang.String[], int);
    descriptor: ([Ljava/lang/String;I)[Ljava/lang/String;

  static se.krka.kahlua.vm.Prototype[] realloc(se.krka.kahlua.vm.Prototype[], int);
    descriptor: ([Lse/krka/kahlua/vm/Prototype;I)[Lse/krka/kahlua/vm/Prototype;

  static int[] realloc(int[], int);
    descriptor: ([II)[I

  static byte[] realloc(byte[], int);
    descriptor: ([BI)[B

  public static int GET_OPCODE(int);
    descriptor: (I)I

  public static int GETARG_A(int);
    descriptor: (I)I

  public static int GETARG_B(int);
    descriptor: (I)I

  public static int GETARG_C(int);
    descriptor: (I)I

  public static int GETARG_Bx(int);
    descriptor: (I)I

  public static int GETARG_sBx(int);
    descriptor: (I)I

  public static boolean ISK(int);
    descriptor: (I)Z

  public static int INDEXK(int);
    descriptor: (I)I

  public static int RKASK(int);
    descriptor: (I)I

  public static int getOpMode(int);
    descriptor: (I)I

  public static int getBMode(int);
    descriptor: (I)I

  public static int getCMode(int);
    descriptor: (I)I

  public static boolean testTMode(int);
    descriptor: (I)Z

  static {};
    descriptor: ()V
}

===== org.luaj.kahluafork.compiler.InstructionPtr =====
Compiled from "InstructionPtr.java"
final class org.luaj.kahluafork.compiler.InstructionPtr {
  final int[] code;
    descriptor: [I
  final int idx;
    descriptor: I
  org.luaj.kahluafork.compiler.InstructionPtr(int[], int);
    descriptor: ([II)V

  int get();
    descriptor: ()I

  void set(int);
    descriptor: (I)V
}

===== org.luaj.kahluafork.compiler.LexState =====
Compiled from "LexState.java"
public final class org.luaj.kahluafork.compiler.LexState {
  public int nCcalls;
    descriptor: I
  protected static final java.lang.String RESERVED_LOCAL_VAR_FOR_CONTROL;
    descriptor: Ljava/lang/String;
  protected static final java.lang.String RESERVED_LOCAL_VAR_FOR_STATE;
    descriptor: Ljava/lang/String;
  protected static final java.lang.String RESERVED_LOCAL_VAR_FOR_GENERATOR;
    descriptor: Ljava/lang/String;
  protected static final java.lang.String RESERVED_LOCAL_VAR_FOR_STEP;
    descriptor: Ljava/lang/String;
  protected static final java.lang.String RESERVED_LOCAL_VAR_FOR_LIMIT;
    descriptor: Ljava/lang/String;
  protected static final java.lang.String RESERVED_LOCAL_VAR_FOR_INDEX;
    descriptor: Ljava/lang/String;
  protected static final java.lang.String[] RESERVED_LOCAL_VAR_KEYWORDS;
    descriptor: [Ljava/lang/String;
  private static final java.util.Hashtable<java.lang.String, java.lang.Boolean> RESERVED_LOCAL_VAR_KEYWORDS_TABLE;
    descriptor: Ljava/util/Hashtable;
  private static final int EOZ;
    descriptor: I
  private static final int MAXSRC;
    descriptor: I
  private static final int MAX_INT;
    descriptor: I
  private static final int UCHAR_MAX;
    descriptor: I
  private static final int LUAI_MAXCCALLS;
    descriptor: I
  static final int NO_JUMP;
    descriptor: I
  static final int OPR_ADD;
    descriptor: I
  static final int OPR_SUB;
    descriptor: I
  static final int OPR_MUL;
    descriptor: I
  static final int OPR_DIV;
    descriptor: I
  static final int OPR_MOD;
    descriptor: I
  static final int OPR_POW;
    descriptor: I
  static final int OPR_CONCAT;
    descriptor: I
  static final int OPR_NE;
    descriptor: I
  static final int OPR_EQ;
    descriptor: I
  static final int OPR_LT;
    descriptor: I
  static final int OPR_LE;
    descriptor: I
  static final int OPR_GT;
    descriptor: I
  static final int OPR_GE;
    descriptor: I
  static final int OPR_AND;
    descriptor: I
  static final int OPR_OR;
    descriptor: I
  static final int OPR_NOBINOPR;
    descriptor: I
  static final int OPR_MINUS;
    descriptor: I
  static final int OPR_NOT;
    descriptor: I
  static final int OPR_LEN;
    descriptor: I
  static final int OPR_NOUNOPR;
    descriptor: I
  static final int VVOID;
    descriptor: I
  static final int VNIL;
    descriptor: I
  static final int VTRUE;
    descriptor: I
  static final int VFALSE;
    descriptor: I
  static final int VK;
    descriptor: I
  static final int VKNUM;
    descriptor: I
  static final int VLOCAL;
    descriptor: I
  static final int VUPVAL;
    descriptor: I
  static final int VGLOBAL;
    descriptor: I
  static final int VINDEXED;
    descriptor: I
  static final int VJMP;
    descriptor: I
  static final int VRELOCABLE;
    descriptor: I
  static final int VNONRELOC;
    descriptor: I
  static final int VCALL;
    descriptor: I
  static final int VVARARG;
    descriptor: I
  int current;
    descriptor: I
  int linenumber;
    descriptor: I
  int lastline;
    descriptor: I
  final org.luaj.kahluafork.compiler.Token t;
    descriptor: Lorg/luaj/kahluafork/compiler/Token;
  final org.luaj.kahluafork.compiler.Token lookahead;
    descriptor: Lorg/luaj/kahluafork/compiler/Token;
  org.luaj.kahluafork.compiler.FuncState fs;
    descriptor: Lorg/luaj/kahluafork/compiler/FuncState;
  java.io.Reader z;
    descriptor: Ljava/io/Reader;
  byte[] buff;
    descriptor: [B
  int nbuff;
    descriptor: I
  java.lang.String source;
    descriptor: Ljava/lang/String;
  static final java.lang.String[] luaX_tokens;
    descriptor: [Ljava/lang/String;
  static final int TK_AND;
    descriptor: I
  static final int TK_BREAK;
    descriptor: I
  static final int TK_DO;
    descriptor: I
  static final int TK_ELSE;
    descriptor: I
  static final int TK_ELSEIF;
    descriptor: I
  static final int TK_END;
    descriptor: I
  static final int TK_FALSE;
    descriptor: I
  static final int TK_FOR;
    descriptor: I
  static final int TK_FUNCTION;
    descriptor: I
  static final int TK_IF;
    descriptor: I
  static final int TK_IN;
    descriptor: I
  static final int TK_LOCAL;
    descriptor: I
  static final int TK_NIL;
    descriptor: I
  static final int TK_NOT;
    descriptor: I
  static final int TK_OR;
    descriptor: I
  static final int TK_REPEAT;
    descriptor: I
  static final int TK_RETURN;
    descriptor: I
  static final int TK_THEN;
    descriptor: I
  static final int TK_TRUE;
    descriptor: I
  static final int TK_UNTIL;
    descriptor: I
  static final int TK_WHILE;
    descriptor: I
  static final int TK_CONCAT;
    descriptor: I
  static final int TK_DOTS;
    descriptor: I
  static final int TK_EQ;
    descriptor: I
  static final int TK_GE;
    descriptor: I
  static final int TK_LE;
    descriptor: I
  static final int TK_NE;
    descriptor: I
  static final int TK_NUMBER;
    descriptor: I
  static final int TK_NAME;
    descriptor: I
  static final int TK_STRING;
    descriptor: I
  static final int TK_EOS;
    descriptor: I
  static final int FIRST_RESERVED;
    descriptor: I
  static final int NUM_RESERVED;
    descriptor: I
  static final java.util.Hashtable<java.lang.String, java.lang.Integer> RESERVED;
    descriptor: Ljava/util/Hashtable;
  static final int[] priorityLeft;
    descriptor: [I
  static final int[] priorityRight;
    descriptor: [I
  static final int UNARY_PRIORITY;
    descriptor: I
  private static final java.lang.String LUA_QS(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static final java.lang.String LUA_QL(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/String;

  public static boolean isReservedKeyword(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  private boolean isalnum(int);
    descriptor: (I)Z

  private boolean isalpha(int);
    descriptor: (I)Z

  private boolean isdigit(int);
    descriptor: (I)Z

  private boolean isspace(int);
    descriptor: (I)Z

  public static se.krka.kahlua.vm.Prototype compile(int, java.io.Reader, java.lang.String, java.lang.String);
    descriptor: (ILjava/io/Reader;Ljava/lang/String;Ljava/lang/String;)Lse/krka/kahlua/vm/Prototype;

  public org.luaj.kahluafork.compiler.LexState(java.io.Reader, int, java.lang.String);
    descriptor: (Ljava/io/Reader;ILjava/lang/String;)V

  void nextChar();
    descriptor: ()V

  boolean currIsNewline();
    descriptor: ()Z

  void save_and_next();
    descriptor: ()V

  void save(int);
    descriptor: (I)V

  java.lang.String token2str(int);
    descriptor: (I)Ljava/lang/String;

  private static boolean iscntrl(int);
    descriptor: (I)Z

  java.lang.String txtToken(int);
    descriptor: (I)Ljava/lang/String;

  void lexerror(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)V

  private static java.lang.String trim(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)Ljava/lang/String;

  void syntaxerror(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  java.lang.String newstring(byte[], int, int);
    descriptor: ([BII)Ljava/lang/String;

  void inclinenumber();
    descriptor: ()V

  private void skipShebang();
    descriptor: ()V

  boolean check_next(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  void str2d(java.lang.String, org.luaj.kahluafork.compiler.Token);
    descriptor: (Ljava/lang/String;Lorg/luaj/kahluafork/compiler/Token;)V

  void read_numeral(org.luaj.kahluafork.compiler.Token);
    descriptor: (Lorg/luaj/kahluafork/compiler/Token;)V

  int skip_sep();
    descriptor: ()I

  void read_long_string(org.luaj.kahluafork.compiler.Token, int);
    descriptor: (Lorg/luaj/kahluafork/compiler/Token;I)V

  void read_string(int, org.luaj.kahluafork.compiler.Token);
    descriptor: (ILorg/luaj/kahluafork/compiler/Token;)V

  int llex(org.luaj.kahluafork.compiler.Token);
    descriptor: (Lorg/luaj/kahluafork/compiler/Token;)I

  void next();
    descriptor: ()V

  void lookahead();
    descriptor: ()V

  boolean hasmultret(int);
    descriptor: (I)Z

  void error_expected(int);
    descriptor: (I)V

  boolean testnext(int);
    descriptor: (I)Z

  void check(int);
    descriptor: (I)V

  void checknext(int);
    descriptor: (I)V

  void check_condition(boolean, java.lang.String);
    descriptor: (ZLjava/lang/String;)V

  void check_match(int, int, int);
    descriptor: (III)V

  java.lang.String str_checkname();
    descriptor: ()Ljava/lang/String;

  void codestring(org.luaj.kahluafork.compiler.ExpDesc, java.lang.String);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;Ljava/lang/String;)V

  void checkname(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  int registerlocalvar(java.lang.String);
    descriptor: (Ljava/lang/String;)I

  void new_localvarliteral(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)V

  void new_localvar(java.lang.String, int, int);
    descriptor: (Ljava/lang/String;II)V

  void new_localvar(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)V

  void adjustlocalvars(int);
    descriptor: (I)V

  void removevars(int);
    descriptor: (I)V

  void singlevar(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void adjust_assign(int, int, org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (IILorg/luaj/kahluafork/compiler/ExpDesc;)V

  void enterlevel();
    descriptor: ()V

  void leavelevel();
    descriptor: ()V

  void pushclosure(org.luaj.kahluafork.compiler.FuncState, org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/FuncState;Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void close_func();
    descriptor: ()V

  void field(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void yindex(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void recfield(org.luaj.kahluafork.compiler.ConsControl);
    descriptor: (Lorg/luaj/kahluafork/compiler/ConsControl;)V

  void listfield(org.luaj.kahluafork.compiler.ConsControl);
    descriptor: (Lorg/luaj/kahluafork/compiler/ConsControl;)V

  void constructor(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  static int luaO_int2fb(int);
    descriptor: (I)I

  void parlist();
    descriptor: ()V

  void body(org.luaj.kahluafork.compiler.ExpDesc, boolean, int);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;ZI)V

  int explist1(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)I

  void funcargs(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void prefixexp(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void primaryexp(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void simpleexp(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  int getunopr(int);
    descriptor: (I)I

  int getbinopr(int);
    descriptor: (I)I

  int subexpr(org.luaj.kahluafork.compiler.ExpDesc, int);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;I)I

  void expr(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  boolean block_follow(int);
    descriptor: (I)Z

  void block();
    descriptor: ()V

  void check_conflict(org.luaj.kahluafork.compiler.LHS_assign, org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/LHS_assign;Lorg/luaj/kahluafork/compiler/ExpDesc;)V

  void assignment(org.luaj.kahluafork.compiler.LHS_assign, int);
    descriptor: (Lorg/luaj/kahluafork/compiler/LHS_assign;I)V

  int cond();
    descriptor: ()I

  void breakstat();
    descriptor: ()V

  void whilestat(int);
    descriptor: (I)V

  void repeatstat(int);
    descriptor: (I)V

  int exp1();
    descriptor: ()I

  void forbody(int, int, int, boolean);
    descriptor: (IIIZ)V

  void fornum(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)V

  void forlist(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  void forstat(int);
    descriptor: (I)V

  int test_then_block();
    descriptor: ()I

  void ifstat(int);
    descriptor: (I)V

  void localfunc();
    descriptor: ()V

  void localstat(int);
    descriptor: (I)V

  boolean funcname(org.luaj.kahluafork.compiler.ExpDesc);
    descriptor: (Lorg/luaj/kahluafork/compiler/ExpDesc;)Z

  void funcstat(int);
    descriptor: (I)V

  void exprstat();
    descriptor: ()V

  void retstat();
    descriptor: ()V

  boolean statement();
    descriptor: ()Z

  void chunk();
    descriptor: ()V

  static {};
    descriptor: ()V
}

===== org.luaj.kahluafork.compiler.LHS_assign =====
Compiled from "LHS_assign.java"
public final class org.luaj.kahluafork.compiler.LHS_assign {
  org.luaj.kahluafork.compiler.LHS_assign prev;
    descriptor: Lorg/luaj/kahluafork/compiler/LHS_assign;
  org.luaj.kahluafork.compiler.ExpDesc v;
    descriptor: Lorg/luaj/kahluafork/compiler/ExpDesc;
  public org.luaj.kahluafork.compiler.LHS_assign();
    descriptor: ()V
}

===== org.luaj.kahluafork.compiler.Token =====
Compiled from "Token.java"
public final class org.luaj.kahluafork.compiler.Token {
  int token;
    descriptor: I
  double r;
    descriptor: D
  java.lang.String ts;
    descriptor: Ljava/lang/String;
  public org.luaj.kahluafork.compiler.Token();
    descriptor: ()V

  public void set(org.luaj.kahluafork.compiler.Token);
    descriptor: (Lorg/luaj/kahluafork/compiler/Token;)V
}

===== se.krka.kahlua.converter.JavaToLuaConverter =====
Compiled from "JavaToLuaConverter.java"
public interface se.krka.kahlua.converter.JavaToLuaConverter<JavaType> {
  public abstract java.lang.Class<JavaType> getJavaType();
    descriptor: ()Ljava/lang/Class;

  public abstract java.lang.Object fromJavaToLua(JavaType);
    descriptor: (Ljava/lang/Object;)Ljava/lang/Object;
}

===== se.krka.kahlua.converter.KahluaConverterManager$1 =====
Compiled from "KahluaConverterManager.java"
class se.krka.kahlua.converter.KahluaConverterManager$1 implements se.krka.kahlua.converter.JavaToLuaConverter<java.lang.Object> {
  se.krka.kahlua.converter.KahluaConverterManager$1();
    descriptor: ()V

  public java.lang.Object fromJavaToLua(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/Object;

  public java.lang.Class<java.lang.Object> getJavaType();
    descriptor: ()Ljava/lang/Class;
}

===== se.krka.kahlua.converter.KahluaConverterManager =====
Compiled from "KahluaConverterManager.java"
public class se.krka.kahlua.converter.KahluaConverterManager {
  private static final java.util.Map<java.lang.Class<?>, java.lang.Class<?>> PRIMITIVE_CLASS;
    descriptor: Ljava/util/Map;
  private static final java.util.Map<java.lang.Class, se.krka.kahlua.converter.LuaToJavaConverter> LUA_NULL_MAP;
    descriptor: Ljava/util/Map;
  private final java.util.Map<java.lang.Class, java.util.Map<java.lang.Class, se.krka.kahlua.converter.LuaToJavaConverter>> luaToJava;
    descriptor: Ljava/util/Map;
  private final java.util.Map<java.lang.Class, java.util.Map<java.lang.Class, se.krka.kahlua.converter.LuaToJavaConverter>> luatoJavaCache;
    descriptor: Ljava/util/Map;
  private static final se.krka.kahlua.converter.JavaToLuaConverter NULL_CONVERTER;
    descriptor: Lse/krka/kahlua/converter/JavaToLuaConverter;
  private final java.util.Map<java.lang.Class, se.krka.kahlua.converter.JavaToLuaConverter> javaToLua;
    descriptor: Ljava/util/Map;
  private final java.util.Map<java.lang.Class, se.krka.kahlua.converter.JavaToLuaConverter> javaToLuaCache;
    descriptor: Ljava/util/Map;
  public se.krka.kahlua.converter.KahluaConverterManager();
    descriptor: ()V

  public void addLuaConverter(se.krka.kahlua.converter.LuaToJavaConverter);
    descriptor: (Lse/krka/kahlua/converter/LuaToJavaConverter;)V

  public void addJavaConverter(se.krka.kahlua.converter.JavaToLuaConverter);
    descriptor: (Lse/krka/kahlua/converter/JavaToLuaConverter;)V

  private java.util.Map<java.lang.Class, se.krka.kahlua.converter.LuaToJavaConverter> getOrCreate(java.util.Map<java.lang.Class, java.util.Map<java.lang.Class, se.krka.kahlua.converter.LuaToJavaConverter>>, java.lang.Class);
    descriptor: (Ljava/util/Map;Ljava/lang/Class;)Ljava/util/Map;

  public <T> T fromLuaToJava(java.lang.Object, java.lang.Class<T>);
    descriptor: (Ljava/lang/Object;Ljava/lang/Class;)Ljava/lang/Object;

  private <T> T tryInterfaces(java.util.Map<java.lang.Class, se.krka.kahlua.converter.LuaToJavaConverter>, java.lang.Class<T>, java.lang.Object);
    descriptor: (Ljava/util/Map;Ljava/lang/Class;Ljava/lang/Object;)Ljava/lang/Object;

  private java.util.Map<java.lang.Class, se.krka.kahlua.converter.LuaToJavaConverter> createLuaCache(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Ljava/util/Map;

  private java.util.Map<java.lang.Class, se.krka.kahlua.converter.LuaToJavaConverter> getLuaCache(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Ljava/util/Map;

  public java.lang.Object fromJavaToLua(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/Object;

  private se.krka.kahlua.converter.JavaToLuaConverter getJavaCache(java.lang.Class);
    descriptor: (Ljava/lang/Class;)Lse/krka/kahlua/converter/JavaToLuaConverter;

  private se.krka.kahlua.converter.JavaToLuaConverter createJavaCache(java.lang.Class);
    descriptor: (Ljava/lang/Class;)Lse/krka/kahlua/converter/JavaToLuaConverter;

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.converter.LuaToJavaConverter =====
Compiled from "LuaToJavaConverter.java"
public interface se.krka.kahlua.converter.LuaToJavaConverter<LuaType, JavaType> {
  public abstract java.lang.Class<LuaType> getLuaType();
    descriptor: ()Ljava/lang/Class;

  public abstract java.lang.Class<JavaType> getJavaType();
    descriptor: ()Ljava/lang/Class;

  public abstract JavaType fromLuaToJava(LuaType, java.lang.Class<JavaType>);
    descriptor: (Ljava/lang/Object;Ljava/lang/Class;)Ljava/lang/Object;
}

===== se.krka.kahlua.converter.MultiJavaToLuaConverter =====
Compiled from "MultiJavaToLuaConverter.java"
public class se.krka.kahlua.converter.MultiJavaToLuaConverter<JavaType> implements se.krka.kahlua.converter.JavaToLuaConverter<JavaType> {
  private final java.util.List<se.krka.kahlua.converter.JavaToLuaConverter> converters;
    descriptor: Ljava/util/List;
  private final java.lang.Class<JavaType> clazz;
    descriptor: Ljava/lang/Class;
  public se.krka.kahlua.converter.MultiJavaToLuaConverter(java.lang.Class<JavaType>);
    descriptor: (Ljava/lang/Class;)V

  public java.lang.Class<JavaType> getJavaType();
    descriptor: ()Ljava/lang/Class;

  public java.lang.Object fromJavaToLua(JavaType);
    descriptor: (Ljava/lang/Object;)Ljava/lang/Object;

  public void add(se.krka.kahlua.converter.JavaToLuaConverter);
    descriptor: (Lse/krka/kahlua/converter/JavaToLuaConverter;)V
}

===== se.krka.kahlua.converter.MultiLuaToJavaConverter =====
Compiled from "MultiLuaToJavaConverter.java"
public class se.krka.kahlua.converter.MultiLuaToJavaConverter<LuaType, JavaType> implements se.krka.kahlua.converter.LuaToJavaConverter<LuaType, JavaType> {
  private final java.util.List<se.krka.kahlua.converter.LuaToJavaConverter<LuaType, JavaType>> converters;
    descriptor: Ljava/util/List;
  private final java.lang.Class<LuaType> luaType;
    descriptor: Ljava/lang/Class;
  private final java.lang.Class<JavaType> javaType;
    descriptor: Ljava/lang/Class;
  public se.krka.kahlua.converter.MultiLuaToJavaConverter(java.lang.Class<LuaType>, java.lang.Class<JavaType>);
    descriptor: (Ljava/lang/Class;Ljava/lang/Class;)V

  public java.lang.Class<LuaType> getLuaType();
    descriptor: ()Ljava/lang/Class;

  public java.lang.Class<JavaType> getJavaType();
    descriptor: ()Ljava/lang/Class;

  public JavaType fromLuaToJava(LuaType, java.lang.Class<JavaType>);
    descriptor: (Ljava/lang/Object;Ljava/lang/Class;)Ljava/lang/Object;

  public void add(se.krka.kahlua.converter.LuaToJavaConverter<LuaType, JavaType>);
    descriptor: (Lse/krka/kahlua/converter/LuaToJavaConverter;)V
}

===== se.krka.kahlua.integration.annotations.Desc =====
Compiled from "Desc.java"
public interface se.krka.kahlua.integration.annotations.Desc extends java.lang.annotation.Annotation {
  public abstract java.lang.String value();
    descriptor: ()Ljava/lang/String;
}

===== se.krka.kahlua.integration.annotations.LuaConstructor =====
Compiled from "LuaConstructor.java"
public interface se.krka.kahlua.integration.annotations.LuaConstructor extends java.lang.annotation.Annotation {
  public abstract java.lang.String name();
    descriptor: ()Ljava/lang/String;
}

===== se.krka.kahlua.integration.annotations.LuaMethod =====
Compiled from "LuaMethod.java"
public interface se.krka.kahlua.integration.annotations.LuaMethod extends java.lang.annotation.Annotation {
  public abstract java.lang.String name();
    descriptor: ()Ljava/lang/String;

  public abstract boolean global();
    descriptor: ()Z
}

===== se.krka.kahlua.integration.doc.ApiDocumentationExporter$1 =====
Compiled from "ApiDocumentationExporter.java"
class se.krka.kahlua.integration.doc.ApiDocumentationExporter$1 implements java.util.Comparator<java.lang.Class<?>> {
  se.krka.kahlua.integration.doc.ApiDocumentationExporter$1(se.krka.kahlua.integration.doc.ApiDocumentationExporter);
    descriptor: (Lse/krka/kahlua/integration/doc/ApiDocumentationExporter;)V

  public int compare(java.lang.Class<?>, java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;Ljava/lang/Class;)I

  public int compare(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)I
}

===== se.krka.kahlua.integration.doc.ApiDocumentationExporter$2 =====
Compiled from "ApiDocumentationExporter.java"
class se.krka.kahlua.integration.doc.ApiDocumentationExporter$2 implements java.util.Comparator<se.krka.kahlua.integration.expose.MethodDebugInformation> {
  se.krka.kahlua.integration.doc.ApiDocumentationExporter$2(se.krka.kahlua.integration.doc.ApiDocumentationExporter);
    descriptor: (Lse/krka/kahlua/integration/doc/ApiDocumentationExporter;)V

  public int compare(se.krka.kahlua.integration.expose.MethodDebugInformation, se.krka.kahlua.integration.expose.MethodDebugInformation);
    descriptor: (Lse/krka/kahlua/integration/expose/MethodDebugInformation;Lse/krka/kahlua/integration/expose/MethodDebugInformation;)I

  public int compare(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)I
}

===== se.krka.kahlua.integration.doc.ApiDocumentationExporter =====
Compiled from "ApiDocumentationExporter.java"
public class se.krka.kahlua.integration.doc.ApiDocumentationExporter implements se.krka.kahlua.integration.doc.ApiInformation {
  private final java.util.Map<java.lang.Class<?>, se.krka.kahlua.integration.expose.ClassDebugInformation> classes;
    descriptor: Ljava/util/Map;
  private final java.util.Map<java.lang.Class<?>, java.util.List<java.lang.Class<?>>> classHierarchy;
    descriptor: Ljava/util/Map;
  private final java.util.List<java.lang.Class<?>> rootClasses;
    descriptor: Ljava/util/List;
  private final java.util.List<java.lang.Class<?>> allClasses;
    descriptor: Ljava/util/List;
  private final java.util.Comparator<java.lang.Class<?>> classSorter;
    descriptor: Ljava/util/Comparator;
  private final java.util.Comparator<se.krka.kahlua.integration.expose.MethodDebugInformation> methodSorter;
    descriptor: Ljava/util/Comparator;
  public se.krka.kahlua.integration.doc.ApiDocumentationExporter(java.util.Map<java.lang.Class<?>, se.krka.kahlua.integration.expose.ClassDebugInformation>);
    descriptor: (Ljava/util/Map;)V

  public void setupHierarchy();
    descriptor: ()V

  public java.util.List<java.lang.Class<?>> getAllClasses();
    descriptor: ()Ljava/util/List;

  public java.util.List<java.lang.Class<?>> getChildrenForClass(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Ljava/util/List;

  public java.util.List<java.lang.Class<?>> getRootClasses();
    descriptor: ()Ljava/util/List;

  private java.util.List<se.krka.kahlua.integration.expose.MethodDebugInformation> getMethods(java.lang.Class<?>, boolean);
    descriptor: (Ljava/lang/Class;Z)Ljava/util/List;

  public java.util.List<se.krka.kahlua.integration.expose.MethodDebugInformation> getFunctionsForClass(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Ljava/util/List;

  public java.util.List<se.krka.kahlua.integration.expose.MethodDebugInformation> getMethodsForClass(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Ljava/util/List;
}

===== se.krka.kahlua.integration.doc.ApiInformation =====
Compiled from "ApiInformation.java"
public interface se.krka.kahlua.integration.doc.ApiInformation {
  public abstract java.util.List<java.lang.Class<?>> getAllClasses();
    descriptor: ()Ljava/util/List;

  public abstract java.util.List<java.lang.Class<?>> getRootClasses();
    descriptor: ()Ljava/util/List;

  public abstract java.util.List<java.lang.Class<?>> getChildrenForClass(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Ljava/util/List;

  public abstract java.util.List<se.krka.kahlua.integration.expose.MethodDebugInformation> getMethodsForClass(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Ljava/util/List;

  public abstract java.util.List<se.krka.kahlua.integration.expose.MethodDebugInformation> getFunctionsForClass(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Ljava/util/List;
}

===== se.krka.kahlua.integration.doc.DokuWikiPrinter =====
Compiled from "DokuWikiPrinter.java"
public class se.krka.kahlua.integration.doc.DokuWikiPrinter {
  private final se.krka.kahlua.integration.doc.ApiInformation information;
    descriptor: Lse/krka/kahlua/integration/doc/ApiInformation;
  private final java.io.PrintWriter writer;
    descriptor: Ljava/io/PrintWriter;
  public se.krka.kahlua.integration.doc.DokuWikiPrinter(java.io.File, se.krka.kahlua.integration.doc.ApiInformation) throws java.io.IOException;
    descriptor: (Ljava/io/File;Lse/krka/kahlua/integration/doc/ApiInformation;)V

  public se.krka.kahlua.integration.doc.DokuWikiPrinter(java.io.Writer, se.krka.kahlua.integration.doc.ApiInformation);
    descriptor: (Ljava/io/Writer;Lse/krka/kahlua/integration/doc/ApiInformation;)V

  public void process();
    descriptor: ()V

  private void printFunctions();
    descriptor: ()V

  private void printClassFunctions(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)V

  private void printFunction(se.krka.kahlua.integration.expose.MethodDebugInformation, java.lang.String);
    descriptor: (Lse/krka/kahlua/integration/expose/MethodDebugInformation;Ljava/lang/String;)V

  private void printClassHierarchy();
    descriptor: ()V

  private void printClassHierarchy(java.lang.Class<?>, java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;Ljava/lang/Class;)V

  private void printMethods(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)V
}

===== se.krka.kahlua.integration.expose.AnnotationUtil =====
Compiled from "AnnotationUtil.java"
public class se.krka.kahlua.integration.expose.AnnotationUtil {
  public se.krka.kahlua.integration.expose.AnnotationUtil();
    descriptor: ()V

  public static <T extends java.lang.annotation.Annotation> T getAnnotation(java.lang.reflect.Method, java.lang.Class<T>);
    descriptor: (Ljava/lang/reflect/Method;Ljava/lang/Class;)Ljava/lang/annotation/Annotation;

  private static <T extends java.lang.annotation.Annotation> T getAnnotation(java.lang.Class<?>, java.lang.String, java.lang.Class<?>[], java.lang.Class<T>);
    descriptor: (Ljava/lang/Class;Ljava/lang/String;[Ljava/lang/Class;Ljava/lang/Class;)Ljava/lang/annotation/Annotation;
}

===== se.krka.kahlua.integration.expose.caller.AbstractCaller =====
Compiled from "AbstractCaller.java"
public abstract class se.krka.kahlua.integration.expose.caller.AbstractCaller implements se.krka.kahlua.integration.expose.caller.Caller {
  protected final java.lang.Class<?>[] parameters;
    descriptor: [Ljava/lang/Class;
  protected final boolean needsMultipleReturnValues;
    descriptor: Z
  protected final java.lang.Class<?> varargType;
    descriptor: Ljava/lang/Class;
  protected se.krka.kahlua.integration.expose.caller.AbstractCaller(java.lang.Class<?>[], boolean);
    descriptor: ([Ljava/lang/Class;Z)V

  public final java.lang.Class<?>[] getParameterTypes();
    descriptor: ()[Ljava/lang/Class;

  public final java.lang.Class<?> getVarargType();
    descriptor: ()Ljava/lang/Class;

  public final boolean hasVararg();
    descriptor: ()Z

  public final boolean needsMultipleReturnValues();
    descriptor: ()Z
}

===== se.krka.kahlua.integration.expose.caller.Caller =====
Compiled from "Caller.java"
public interface se.krka.kahlua.integration.expose.caller.Caller {
  public abstract void call(java.lang.Object, se.krka.kahlua.integration.expose.ReturnValues, java.lang.Object[]) throws java.lang.IllegalArgumentException, java.lang.IllegalAccessException, java.lang.reflect.InvocationTargetException, java.lang.InstantiationException;
    descriptor: (Ljava/lang/Object;Lse/krka/kahlua/integration/expose/ReturnValues;[Ljava/lang/Object;)V

  public abstract java.lang.Class<?>[] getParameterTypes();
    descriptor: ()[Ljava/lang/Class;

  public abstract boolean needsMultipleReturnValues();
    descriptor: ()Z

  public abstract boolean hasSelf();
    descriptor: ()Z

  public abstract java.lang.Class<?> getVarargType();
    descriptor: ()Ljava/lang/Class;

  public abstract boolean hasVararg();
    descriptor: ()Z

  public abstract java.lang.String getDescriptor();
    descriptor: ()Ljava/lang/String;
}

===== se.krka.kahlua.integration.expose.caller.ConstructorCaller =====
Compiled from "ConstructorCaller.java"
public class se.krka.kahlua.integration.expose.caller.ConstructorCaller extends se.krka.kahlua.integration.expose.caller.AbstractCaller {
  private final java.lang.reflect.Constructor<?> constructor;
    descriptor: Ljava/lang/reflect/Constructor;
  public se.krka.kahlua.integration.expose.caller.ConstructorCaller(java.lang.reflect.Constructor<?>);
    descriptor: (Ljava/lang/reflect/Constructor;)V

  public void call(java.lang.Object, se.krka.kahlua.integration.expose.ReturnValues, java.lang.Object[]) throws java.lang.IllegalArgumentException, java.lang.InstantiationException, java.lang.IllegalAccessException, java.lang.reflect.InvocationTargetException;
    descriptor: (Ljava/lang/Object;Lse/krka/kahlua/integration/expose/ReturnValues;[Ljava/lang/Object;)V

  public boolean hasSelf();
    descriptor: ()Z

  public java.lang.String getDescriptor();
    descriptor: ()Ljava/lang/String;

  public boolean equals(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Z

  public int hashCode();
    descriptor: ()I
}

===== se.krka.kahlua.integration.expose.caller.MethodCaller =====
Compiled from "MethodCaller.java"
public class se.krka.kahlua.integration.expose.caller.MethodCaller extends se.krka.kahlua.integration.expose.caller.AbstractCaller {
  private final java.lang.reflect.Method method;
    descriptor: Ljava/lang/reflect/Method;
  private final java.lang.Object owner;
    descriptor: Ljava/lang/Object;
  private final boolean hasSelf;
    descriptor: Z
  private final boolean hasReturnValue;
    descriptor: Z
  public se.krka.kahlua.integration.expose.caller.MethodCaller(java.lang.reflect.Method, java.lang.Object, boolean);
    descriptor: (Ljava/lang/reflect/Method;Ljava/lang/Object;Z)V

  public void call(java.lang.Object, se.krka.kahlua.integration.expose.ReturnValues, java.lang.Object[]) throws java.lang.IllegalArgumentException, java.lang.IllegalAccessException, java.lang.reflect.InvocationTargetException;
    descriptor: (Ljava/lang/Object;Lse/krka/kahlua/integration/expose/ReturnValues;[Ljava/lang/Object;)V

  private static void logException(java.lang.Throwable);
    descriptor: (Ljava/lang/Throwable;)V

  public boolean hasSelf();
    descriptor: ()Z

  public java.lang.String getDescriptor();
    descriptor: ()Ljava/lang/String;

  public boolean equals(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Z

  public int hashCode();
    descriptor: ()I
}

===== se.krka.kahlua.integration.expose.ClassDebugInformation =====
Compiled from "ClassDebugInformation.java"
public class se.krka.kahlua.integration.expose.ClassDebugInformation {
  private final java.util.Map<java.lang.String, se.krka.kahlua.integration.expose.MethodDebugInformation> methods;
    descriptor: Ljava/util/Map;
  public se.krka.kahlua.integration.expose.ClassDebugInformation(java.lang.Class<?>, se.krka.kahlua.integration.processor.ClassParameterInformation);
    descriptor: (Ljava/lang/Class;Lse/krka/kahlua/integration/processor/ClassParameterInformation;)V

  private void addContent(java.lang.Class<?>, se.krka.kahlua.integration.processor.ClassParameterInformation);
    descriptor: (Ljava/lang/Class;Lse/krka/kahlua/integration/processor/ClassParameterInformation;)V

  private void addConstructors(java.lang.Class<?>, se.krka.kahlua.integration.processor.ClassParameterInformation);
    descriptor: (Ljava/lang/Class;Lse/krka/kahlua/integration/processor/ClassParameterInformation;)V

  private void addMethod(se.krka.kahlua.integration.processor.ClassParameterInformation, java.lang.reflect.Type[], java.lang.String, java.lang.reflect.Type, java.lang.annotation.Annotation[][], java.lang.String, boolean, se.krka.kahlua.integration.annotations.Desc);
    descriptor: (Lse/krka/kahlua/integration/processor/ClassParameterInformation;[Ljava/lang/reflect/Type;Ljava/lang/String;Ljava/lang/reflect/Type;[[Ljava/lang/annotation/Annotation;Ljava/lang/String;ZLse/krka/kahlua/integration/annotations/Desc;)V

  private java.lang.String getDescription(java.lang.annotation.Annotation[]);
    descriptor: ([Ljava/lang/annotation/Annotation;)Ljava/lang/String;

  private static java.lang.String getDescription(se.krka.kahlua.integration.annotations.Desc);
    descriptor: (Lse/krka/kahlua/integration/annotations/Desc;)Ljava/lang/String;

  private static boolean isStatic(int);
    descriptor: (I)Z

  private static boolean isGlobal(se.krka.kahlua.integration.annotations.LuaMethod, boolean);
    descriptor: (Lse/krka/kahlua/integration/annotations/LuaMethod;Z)Z

  private static java.lang.String getName(se.krka.kahlua.integration.annotations.LuaMethod, java.lang.String);
    descriptor: (Lse/krka/kahlua/integration/annotations/LuaMethod;Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String getName(se.krka.kahlua.integration.annotations.LuaConstructor, java.lang.String);
    descriptor: (Lse/krka/kahlua/integration/annotations/LuaConstructor;Ljava/lang/String;)Ljava/lang/String;

  public java.util.Map<java.lang.String, se.krka.kahlua.integration.expose.MethodDebugInformation> getMethods();
    descriptor: ()Ljava/util/Map;
}

===== se.krka.kahlua.integration.expose.LuaJavaClassExposer$1 =====
Compiled from "LuaJavaClassExposer.java"
class se.krka.kahlua.integration.expose.LuaJavaClassExposer$1 implements se.krka.kahlua.vm.JavaFunction {
  se.krka.kahlua.integration.expose.LuaJavaClassExposer$1(se.krka.kahlua.integration.expose.LuaJavaClassExposer);
    descriptor: (Lse/krka/kahlua/integration/expose/LuaJavaClassExposer;)V

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I
}

===== se.krka.kahlua.integration.expose.LuaJavaClassExposer =====
Compiled from "LuaJavaClassExposer.java"
public class se.krka.kahlua.integration.expose.LuaJavaClassExposer {
  private static final java.util.Set<java.lang.String> IGNORED_METHOD_NAMES;
    descriptor: Ljava/util/Set;
  private static final java.util.Set<java.lang.reflect.Method> IGNORED_METHODS;
    descriptor: Ljava/util/Set;
  private static final java.lang.Object DEBUGINFO_KEY;
    descriptor: Ljava/lang/Object;
  private final se.krka.kahlua.converter.KahluaConverterManager manager;
    descriptor: Lse/krka/kahlua/converter/KahluaConverterManager;
  private final se.krka.kahlua.vm.Platform platform;
    descriptor: Lse/krka/kahlua/vm/Platform;
  private final se.krka.kahlua.vm.KahluaTable environment;
    descriptor: Lse/krka/kahlua/vm/KahluaTable;
  private final se.krka.kahlua.vm.KahluaTable classMetatables;
    descriptor: Lse/krka/kahlua/vm/KahluaTable;
  private final java.util.Set<java.lang.reflect.Type> visitedTypes;
    descriptor: Ljava/util/Set;
  private final se.krka.kahlua.vm.KahluaTable autoExposeBase;
    descriptor: Lse/krka/kahlua/vm/KahluaTable;
  private final java.util.Map<java.lang.Class<?>, java.lang.Boolean> shouldExposeCache;
    descriptor: Ljava/util/Map;
  public final java.util.HashMap<java.lang.String, java.lang.Class<?>> typeMap;
    descriptor: Ljava/util/HashMap;
  private static final java.util.Set<java.lang.Class<?>> DISALLOWED_CLASSES;
    descriptor: Ljava/util/Set;
  public static boolean isDisallowed(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Z

  public se.krka.kahlua.integration.expose.LuaJavaClassExposer(se.krka.kahlua.converter.KahluaConverterManager, se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/converter/KahluaConverterManager;Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)V

  public se.krka.kahlua.integration.expose.LuaJavaClassExposer(se.krka.kahlua.converter.KahluaConverterManager, se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/converter/KahluaConverterManager;Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;Lse/krka/kahlua/vm/KahluaTable;)V

  public java.util.Map<java.lang.Class<?>, se.krka.kahlua.integration.expose.ClassDebugInformation> getClassDebugInformation();
    descriptor: ()Ljava/util/Map;

  private se.krka.kahlua.vm.KahluaTable getMetaTable(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Lse/krka/kahlua/vm/KahluaTable;

  private se.krka.kahlua.vm.KahluaTable getIndexTable(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaTable;

  public void exposeGlobalObjectFunction(se.krka.kahlua.vm.KahluaTable, java.lang.Object, java.lang.reflect.Method);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;Ljava/lang/reflect/Method;)V

  public void exposeGlobalObjectFunction(se.krka.kahlua.vm.KahluaTable, java.lang.Object, java.lang.reflect.Method, java.lang.String);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;Ljava/lang/reflect/Method;Ljava/lang/String;)V

  public void exposeGlobalClassFunction(se.krka.kahlua.vm.KahluaTable, java.lang.Class<?>, java.lang.reflect.Constructor<?>, java.lang.String);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Class;Ljava/lang/reflect/Constructor;Ljava/lang/String;)V

  private se.krka.kahlua.integration.expose.LuaJavaInvoker getMethodInvoker(java.lang.Class<?>, java.lang.reflect.Method, java.lang.String, java.lang.Object, boolean);
    descriptor: (Ljava/lang/Class;Ljava/lang/reflect/Method;Ljava/lang/String;Ljava/lang/Object;Z)Lse/krka/kahlua/integration/expose/LuaJavaInvoker;

  private se.krka.kahlua.integration.expose.LuaJavaInvoker getConstructorInvoker(java.lang.Class<?>, java.lang.reflect.Constructor<?>, java.lang.String);
    descriptor: (Ljava/lang/Class;Ljava/lang/reflect/Constructor;Ljava/lang/String;)Lse/krka/kahlua/integration/expose/LuaJavaInvoker;

  private se.krka.kahlua.integration.expose.LuaJavaInvoker getMethodInvoker(java.lang.Class<?>, java.lang.reflect.Method, java.lang.String);
    descriptor: (Ljava/lang/Class;Ljava/lang/reflect/Method;Ljava/lang/String;)Lse/krka/kahlua/integration/expose/LuaJavaInvoker;

  private se.krka.kahlua.integration.expose.LuaJavaInvoker getGlobalInvoker(java.lang.Class<?>, java.lang.reflect.Method, java.lang.String);
    descriptor: (Ljava/lang/Class;Ljava/lang/reflect/Method;Ljava/lang/String;)Lse/krka/kahlua/integration/expose/LuaJavaInvoker;

  public void exposeGlobalClassFunction(se.krka.kahlua.vm.KahluaTable, java.lang.Class<?>, java.lang.reflect.Method, java.lang.String);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Class;Ljava/lang/reflect/Method;Ljava/lang/String;)V

  public void exposeMethod(java.lang.Class<?>, java.lang.reflect.Method, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/lang/Class;Ljava/lang/reflect/Method;Lse/krka/kahlua/vm/KahluaTable;)V

  public void exposeMethod(java.lang.Class<?>, java.lang.reflect.Method, java.lang.String, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/lang/Class;Ljava/lang/reflect/Method;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)V

  private void addInvoker(se.krka.kahlua.vm.KahluaTable, java.lang.String, se.krka.kahlua.integration.expose.LuaJavaInvoker);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/String;Lse/krka/kahlua/integration/expose/LuaJavaInvoker;)V

  public boolean shouldExpose(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Z

  private void setupMetaTables(java.lang.Class<?>, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/lang/Class;Lse/krka/kahlua/vm/KahluaTable;)V

  private void addJavaEquals(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V

  public void exposeGlobalFunctions(java.lang.Object);
    descriptor: (Ljava/lang/Object;)V

  public void exposeLikeJava(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)V

  public void exposeLikeJava(java.lang.Class<?>, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/lang/Class;Lse/krka/kahlua/vm/KahluaTable;)V

  private void exposeStatics(java.lang.Class<?>, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/lang/Class;Lse/krka/kahlua/vm/KahluaTable;)V

  private void exposeMethods(java.lang.Class<?>, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/lang/Class;Lse/krka/kahlua/vm/KahluaTable;)V

  private se.krka.kahlua.vm.KahluaTable createTableStructure(se.krka.kahlua.vm.KahluaTable, java.lang.String[]);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;[Ljava/lang/String;)Lse/krka/kahlua/vm/KahluaTable;

  public boolean isExposed(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Z

  se.krka.kahlua.integration.expose.ClassDebugInformation getDebugdata(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Lse/krka/kahlua/integration/expose/ClassDebugInformation;

  se.krka.kahlua.integration.expose.ClassDebugInformation getDebugdataA(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Lse/krka/kahlua/integration/expose/ClassDebugInformation;

  private void readDebugDataD(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)V

  public java.lang.String getDefinition(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/String;

  public void exposeLikeJavaRecursively(java.lang.reflect.Type, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/lang/reflect/Type;Lse/krka/kahlua/vm/KahluaTable;)V

  private void exposeLikeJava(se.krka.kahlua.vm.KahluaTable, java.util.Set<java.lang.reflect.Type>, java.lang.reflect.Type);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/util/Set;Ljava/lang/reflect/Type;)V

  private void exposeList(se.krka.kahlua.vm.KahluaTable, java.util.Set<java.lang.reflect.Type>, java.lang.reflect.Type[]);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/util/Set;[Ljava/lang/reflect/Type;)V

  private void exposeLikeJavaByClass(se.krka.kahlua.vm.KahluaTable, java.util.Set<java.lang.reflect.Type>, java.lang.Class<?>);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/util/Set;Ljava/lang/Class;)V

  public void destroy();
    descriptor: ()V

  private static boolean isPublic(java.lang.reflect.Member);
    descriptor: (Ljava/lang/reflect/Member;)Z

  private static boolean isAbstract(java.lang.reflect.Member);
    descriptor: (Ljava/lang/reflect/Member;)Z

  private static boolean isInterface(java.lang.reflect.Member);
    descriptor: (Ljava/lang/reflect/Member;)Z

  private static boolean isStatic(java.lang.reflect.Member);
    descriptor: (Ljava/lang/reflect/Member;)Z

  private static boolean lambda$static$0(java.lang.reflect.Method);
    descriptor: (Ljava/lang/reflect/Method;)Z

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.integration.expose.LuaJavaInvoker =====
Compiled from "LuaJavaInvoker.java"
public class se.krka.kahlua.integration.expose.LuaJavaInvoker implements se.krka.kahlua.vm.JavaFunction {
  private final se.krka.kahlua.integration.expose.LuaJavaClassExposer exposer;
    descriptor: Lse/krka/kahlua/integration/expose/LuaJavaClassExposer;
  private final se.krka.kahlua.converter.KahluaConverterManager manager;
    descriptor: Lse/krka/kahlua/converter/KahluaConverterManager;
  private final java.lang.Class<?> clazz;
    descriptor: Ljava/lang/Class;
  private final java.lang.String name;
    descriptor: Ljava/lang/String;
  private final se.krka.kahlua.integration.expose.caller.Caller caller;
    descriptor: Lse/krka/kahlua/integration/expose/caller/Caller;
  private final java.lang.Class<?>[] parameterTypes;
    descriptor: [Ljava/lang/Class;
  private final int numMethodParams;
    descriptor: I
  private final java.lang.Class<?> varargType;
    descriptor: Ljava/lang/Class;
  private final boolean hasSelf;
    descriptor: Z
  private final boolean needsReturnValues;
    descriptor: Z
  private final boolean hasVarargs;
    descriptor: Z
  public se.krka.kahlua.integration.expose.LuaJavaInvoker(se.krka.kahlua.integration.expose.LuaJavaClassExposer, se.krka.kahlua.converter.KahluaConverterManager, java.lang.Class<?>, java.lang.String, se.krka.kahlua.integration.expose.caller.Caller);
    descriptor: (Lse/krka/kahlua/integration/expose/LuaJavaClassExposer;Lse/krka/kahlua/converter/KahluaConverterManager;Ljava/lang/Class;Ljava/lang/String;Lse/krka/kahlua/integration/expose/caller/Caller;)V

  private int toInt(boolean);
    descriptor: (Z)I

  public se.krka.kahlua.integration.expose.MethodArguments prepareCall(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)Lse/krka/kahlua/integration/expose/MethodArguments;

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public int call(se.krka.kahlua.integration.expose.MethodArguments);
    descriptor: (Lse/krka/kahlua/integration/expose/MethodArguments;)I

  private java.lang.Object convert(java.lang.Object, java.lang.Class<?>);
    descriptor: (Ljava/lang/Object;Ljava/lang/Class;)Ljava/lang/Object;

  private java.lang.String syntaxErrorMessage(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private java.lang.String newError(int, java.lang.String);
    descriptor: (ILjava/lang/String;)Ljava/lang/String;

  private java.lang.String getFunctionSyntax();
    descriptor: ()Ljava/lang/String;

  public se.krka.kahlua.integration.expose.MethodDebugInformation getMethodDebugData();
    descriptor: ()Lse/krka/kahlua/integration/expose/MethodDebugInformation;

  private java.lang.String getParameterName(int);
    descriptor: (I)Ljava/lang/String;

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;

  public int getNumMethodParams();
    descriptor: ()I

  public boolean equals(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Z

  public int hashCode();
    descriptor: ()I

  public boolean matchesArgumentTypes(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)Z

  public boolean matchesArgumentTypesOrPrimitives(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)Z

  public boolean isAllInt();
    descriptor: ()Z
}

===== se.krka.kahlua.integration.expose.MethodArguments =====
Compiled from "MethodArguments.java"
public class se.krka.kahlua.integration.expose.MethodArguments {
  private se.krka.kahlua.integration.expose.ReturnValues returnValues;
    descriptor: Lse/krka/kahlua/integration/expose/ReturnValues;
  private java.lang.Object self;
    descriptor: Ljava/lang/Object;
  private final java.lang.Object[] params;
    descriptor: [Ljava/lang/Object;
  private java.lang.String failure;
    descriptor: Ljava/lang/String;
  private boolean valid;
    descriptor: Z
  private static final int MAX_PARAMS;
    descriptor: I
  private static final int INITIAL_POOL_SIZE;
    descriptor: I
  private static final java.util.ArrayList<se.krka.kahlua.integration.expose.MethodArguments>[] Pools;
    descriptor: [Ljava/util/ArrayList;
  private static final int[] minPoolSize;
    descriptor: [I
  public static se.krka.kahlua.integration.expose.MethodArguments get(int);
    descriptor: (I)Lse/krka/kahlua/integration/expose/MethodArguments;

  public static void put(se.krka.kahlua.integration.expose.MethodArguments);
    descriptor: (Lse/krka/kahlua/integration/expose/MethodArguments;)V

  public se.krka.kahlua.integration.expose.MethodArguments(int);
    descriptor: (I)V

  public se.krka.kahlua.integration.expose.ReturnValues getReturnValues();
    descriptor: ()Lse/krka/kahlua/integration/expose/ReturnValues;

  public java.lang.Object getSelf();
    descriptor: ()Ljava/lang/Object;

  public java.lang.Object[] getParams();
    descriptor: ()[Ljava/lang/Object;

  public void fail(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public void setSelf(java.lang.Object);
    descriptor: (Ljava/lang/Object;)V

  public java.lang.String getFailure();
    descriptor: ()Ljava/lang/String;

  public void setReturnValues(se.krka.kahlua.integration.expose.ReturnValues);
    descriptor: (Lse/krka/kahlua/integration/expose/ReturnValues;)V

  public void assertValid();
    descriptor: ()V

  public boolean isValid();
    descriptor: ()Z

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.integration.expose.MethodDebugInformation =====
Compiled from "MethodDebugInformation.java"
public class se.krka.kahlua.integration.expose.MethodDebugInformation {
  private final java.lang.String luaName;
    descriptor: Ljava/lang/String;
  private final boolean isMethod;
    descriptor: Z
  private final java.util.List<se.krka.kahlua.integration.expose.MethodParameter> parameters;
    descriptor: Ljava/util/List;
  private final java.lang.String returnType;
    descriptor: Ljava/lang/String;
  private final java.lang.String returnDescription;
    descriptor: Ljava/lang/String;
  public se.krka.kahlua.integration.expose.MethodDebugInformation(java.lang.String, boolean, java.util.List<se.krka.kahlua.integration.expose.MethodParameter>, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;ZLjava/util/List;Ljava/lang/String;Ljava/lang/String;)V

  public java.lang.String getLuaName();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getLuaDescription();
    descriptor: ()Ljava/lang/String;

  public boolean isMethod();
    descriptor: ()Z

  public java.util.List<se.krka.kahlua.integration.expose.MethodParameter> getParameters();
    descriptor: ()Ljava/util/List;

  public java.lang.String getReturnDescription();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getReturnType();
    descriptor: ()Ljava/lang/String;

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;

  private java.lang.String getLuaParameterList();
    descriptor: ()Ljava/lang/String;

  private java.lang.String getParameterList();
    descriptor: ()Ljava/lang/String;
}

===== se.krka.kahlua.integration.expose.MethodParameter =====
Compiled from "MethodParameter.java"
public class se.krka.kahlua.integration.expose.MethodParameter {
  private final java.lang.String name;
    descriptor: Ljava/lang/String;
  private final java.lang.String type;
    descriptor: Ljava/lang/String;
  private final java.lang.String description;
    descriptor: Ljava/lang/String;
  public se.krka.kahlua.integration.expose.MethodParameter(java.lang.String, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V

  public java.lang.String getName();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getType();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getDescription();
    descriptor: ()Ljava/lang/String;
}

===== se.krka.kahlua.integration.expose.MultiLuaJavaInvoker$1 =====
Compiled from "MultiLuaJavaInvoker.java"
class se.krka.kahlua.integration.expose.MultiLuaJavaInvoker$1 implements java.util.Comparator<se.krka.kahlua.integration.expose.LuaJavaInvoker> {
  se.krka.kahlua.integration.expose.MultiLuaJavaInvoker$1();
    descriptor: ()V

  public int compare(se.krka.kahlua.integration.expose.LuaJavaInvoker, se.krka.kahlua.integration.expose.LuaJavaInvoker);
    descriptor: (Lse/krka/kahlua/integration/expose/LuaJavaInvoker;Lse/krka/kahlua/integration/expose/LuaJavaInvoker;)I

  public int compare(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)I
}

===== se.krka.kahlua.integration.expose.MultiLuaJavaInvoker =====
Compiled from "MultiLuaJavaInvoker.java"
public class se.krka.kahlua.integration.expose.MultiLuaJavaInvoker implements se.krka.kahlua.vm.JavaFunction {
  private final java.util.List<se.krka.kahlua.integration.expose.LuaJavaInvoker> invokers;
    descriptor: Ljava/util/List;
  private static final java.util.Comparator<? super se.krka.kahlua.integration.expose.LuaJavaInvoker> COMPARATOR;
    descriptor: Ljava/util/Comparator;
  public se.krka.kahlua.integration.expose.MultiLuaJavaInvoker();
    descriptor: ()V

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public java.lang.String getMethodSignature(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)Ljava/lang/String;

  public java.lang.String getMethodName();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getParametersString(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)Ljava/lang/String;

  public void addInvoker(se.krka.kahlua.integration.expose.LuaJavaInvoker);
    descriptor: (Lse/krka/kahlua/integration/expose/LuaJavaInvoker;)V

  public java.util.List<se.krka.kahlua.integration.expose.LuaJavaInvoker> getInvokers();
    descriptor: ()Ljava/util/List;

  public boolean equals(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Z

  public int hashCode();
    descriptor: ()I

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.integration.expose.ReturnValues =====
Compiled from "ReturnValues.java"
public class se.krka.kahlua.integration.expose.ReturnValues {
  private se.krka.kahlua.converter.KahluaConverterManager manager;
    descriptor: Lse/krka/kahlua/converter/KahluaConverterManager;
  private se.krka.kahlua.vm.LuaCallFrame callFrame;
    descriptor: Lse/krka/kahlua/vm/LuaCallFrame;
  private int args;
    descriptor: I
  private static final int INITIAL_POOL_SIZE;
    descriptor: I
  private static final java.util.ArrayList<se.krka.kahlua.integration.expose.ReturnValues> Pool;
    descriptor: Ljava/util/ArrayList;
  private static int minPoolSize;
    descriptor: I
  public static se.krka.kahlua.integration.expose.ReturnValues get(se.krka.kahlua.converter.KahluaConverterManager, se.krka.kahlua.vm.LuaCallFrame);
    descriptor: (Lse/krka/kahlua/converter/KahluaConverterManager;Lse/krka/kahlua/vm/LuaCallFrame;)Lse/krka/kahlua/integration/expose/ReturnValues;

  public static void put(se.krka.kahlua.integration.expose.ReturnValues);
    descriptor: (Lse/krka/kahlua/integration/expose/ReturnValues;)V

  se.krka.kahlua.integration.expose.ReturnValues(se.krka.kahlua.converter.KahluaConverterManager, se.krka.kahlua.vm.LuaCallFrame);
    descriptor: (Lse/krka/kahlua/converter/KahluaConverterManager;Lse/krka/kahlua/vm/LuaCallFrame;)V

  public se.krka.kahlua.integration.expose.ReturnValues push(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Lse/krka/kahlua/integration/expose/ReturnValues;

  public se.krka.kahlua.integration.expose.ReturnValues push(java.lang.Object...);
    descriptor: ([Ljava/lang/Object;)Lse/krka/kahlua/integration/expose/ReturnValues;

  int getNArguments();
    descriptor: ()I

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.integration.expose.TypeUtil =====
Compiled from "TypeUtil.java"
public class se.krka.kahlua.integration.expose.TypeUtil {
  private static final java.util.regex.Pattern pattern;
    descriptor: Ljava/util/regex/Pattern;
  public se.krka.kahlua.integration.expose.TypeUtil();
    descriptor: ()V

  public static java.lang.String removePackages(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static java.lang.String getClassName(java.lang.reflect.Type);
    descriptor: (Ljava/lang/reflect/Type;)Ljava/lang/String;

  static java.lang.String handleBounds(java.lang.String, java.lang.reflect.Type[], java.lang.reflect.Type[]);
    descriptor: (Ljava/lang/String;[Ljava/lang/reflect/Type;[Ljava/lang/reflect/Type;)Ljava/lang/String;

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.integration.LuaCaller =====
Compiled from "LuaCaller.java"
public class se.krka.kahlua.integration.LuaCaller {
  private final se.krka.kahlua.converter.KahluaConverterManager converterManager;
    descriptor: Lse/krka/kahlua/converter/KahluaConverterManager;
  public se.krka.kahlua.integration.LuaCaller(se.krka.kahlua.converter.KahluaConverterManager);
    descriptor: (Lse/krka/kahlua/converter/KahluaConverterManager;)V

  public void pcallvoid(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;Ljava/lang/Object;)V

  public void pcallvoid(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V

  public void pcallvoid(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V

  public java.lang.Boolean pcallBoolean(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Boolean;

  public java.lang.Boolean pcallBoolean(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Boolean;

  public void pcallvoid(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object[]);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;[Ljava/lang/Object;)V

  public java.lang.Object[] pcall(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object...);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;[Ljava/lang/Object;)[Ljava/lang/Object;

  public java.lang.Object[] pcall(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;Ljava/lang/Object;)[Ljava/lang/Object;

  public java.lang.Boolean protectedCallBoolean(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Boolean;

  public java.lang.Boolean protectedCallBoolean(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Boolean;

  public java.lang.Boolean protectedCallBoolean(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Boolean;

  public java.lang.Boolean pcallBoolean(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object[]);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Boolean;

  public se.krka.kahlua.integration.LuaReturn protectedCall(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object...);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;[Ljava/lang/Object;)Lse/krka/kahlua/integration/LuaReturn;

  public void protectedCallVoid(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;Ljava/lang/Object;)V

  public void protectedCallVoid(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V

  public void protectedCallVoid(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V

  public void protectedCallVoid(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object[]);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;[Ljava/lang/Object;)V

  public java.lang.Boolean protectedCallBoolean(se.krka.kahlua.vm.KahluaThread, java.lang.Object, java.lang.Object[]);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Boolean;
}

===== se.krka.kahlua.integration.LuaFail =====
Compiled from "LuaFail.java"
public class se.krka.kahlua.integration.LuaFail extends se.krka.kahlua.integration.LuaReturn {
  se.krka.kahlua.integration.LuaFail(java.lang.Object[]);
    descriptor: ([Ljava/lang/Object;)V

  public boolean isSuccess();
    descriptor: ()Z

  public java.lang.Object getErrorObject();
    descriptor: ()Ljava/lang/Object;

  public java.lang.String getErrorString();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getLuaStackTrace();
    descriptor: ()Ljava/lang/String;

  public java.lang.RuntimeException getJavaException();
    descriptor: ()Ljava/lang/RuntimeException;

  public int size();
    descriptor: ()I

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;
}

===== se.krka.kahlua.integration.LuaReturn =====
Compiled from "LuaReturn.java"
public abstract class se.krka.kahlua.integration.LuaReturn extends java.util.AbstractList<java.lang.Object> {
  protected final java.lang.Object[] returnValues;
    descriptor: [Ljava/lang/Object;
  protected se.krka.kahlua.integration.LuaReturn(java.lang.Object[]);
    descriptor: ([Ljava/lang/Object;)V

  public abstract boolean isSuccess();
    descriptor: ()Z

  public abstract java.lang.Object getErrorObject();
    descriptor: ()Ljava/lang/Object;

  public abstract java.lang.String getErrorString();
    descriptor: ()Ljava/lang/String;

  public abstract java.lang.String getLuaStackTrace();
    descriptor: ()Ljava/lang/String;

  public abstract java.lang.RuntimeException getJavaException();
    descriptor: ()Ljava/lang/RuntimeException;

  public java.lang.Object getFirst();
    descriptor: ()Ljava/lang/Object;

  public java.lang.Object getSecond();
    descriptor: ()Ljava/lang/Object;

  public java.lang.Object getThird();
    descriptor: ()Ljava/lang/Object;

  public java.lang.Object get(int);
    descriptor: (I)Ljava/lang/Object;

  public int size();
    descriptor: ()I

  public static se.krka.kahlua.integration.LuaReturn createReturn(java.lang.Object[]);
    descriptor: ([Ljava/lang/Object;)Lse/krka/kahlua/integration/LuaReturn;
}

===== se.krka.kahlua.integration.LuaSuccess =====
Compiled from "LuaSuccess.java"
public class se.krka.kahlua.integration.LuaSuccess extends se.krka.kahlua.integration.LuaReturn {
  se.krka.kahlua.integration.LuaSuccess(java.lang.Object[]);
    descriptor: ([Ljava/lang/Object;)V

  public boolean isSuccess();
    descriptor: ()Z

  public java.lang.Object getErrorObject();
    descriptor: ()Ljava/lang/Object;

  public java.lang.String getErrorString();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getLuaStackTrace();
    descriptor: ()Ljava/lang/String;

  public java.lang.RuntimeException getJavaException();
    descriptor: ()Ljava/lang/RuntimeException;
}

===== se.krka.kahlua.integration.processor.ClassParameterInformation =====
Compiled from "ClassParameterInformation.java"
public class se.krka.kahlua.integration.processor.ClassParameterInformation implements java.io.Serializable {
  private static final long serialVersionUID;
    descriptor: J
  private final java.lang.String packageName;
    descriptor: Ljava/lang/String;
  private final java.lang.String simpleClassName;
    descriptor: Ljava/lang/String;
  public java.util.Map<java.lang.String, se.krka.kahlua.integration.processor.MethodParameterInformation> methods;
    descriptor: Ljava/util/Map;
  private se.krka.kahlua.integration.processor.ClassParameterInformation();
    descriptor: ()V

  public se.krka.kahlua.integration.processor.ClassParameterInformation(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)V

  public se.krka.kahlua.integration.processor.ClassParameterInformation(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)V

  public java.lang.String getPackageName();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getSimpleClassName();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getFullClassName();
    descriptor: ()Ljava/lang/String;

  public static se.krka.kahlua.integration.processor.ClassParameterInformation getFromStream(java.lang.Class<?>) throws java.io.IOException, java.lang.ClassNotFoundException;
    descriptor: (Ljava/lang/Class;)Lse/krka/kahlua/integration/processor/ClassParameterInformation;

  private static java.lang.String getFileName(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Ljava/lang/String;

  private static java.lang.String getSimpleName(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Ljava/lang/String;

  public void saveToStream(java.io.OutputStream) throws java.io.IOException;
    descriptor: (Ljava/io/OutputStream;)V

  public java.lang.String getFileName();
    descriptor: ()Ljava/lang/String;
}

===== se.krka.kahlua.integration.processor.DescriptorUtil =====
Compiled from "DescriptorUtil.java"
public class se.krka.kahlua.integration.processor.DescriptorUtil {
  public se.krka.kahlua.integration.processor.DescriptorUtil();
    descriptor: ()V

  public static java.lang.String getDescriptor(java.lang.String, java.util.List<? extends javax.lang.model.element.VariableElement>);
    descriptor: (Ljava/lang/String;Ljava/util/List;)Ljava/lang/String;

  public static java.lang.String getDescriptor(java.lang.reflect.Constructor<?>);
    descriptor: (Ljava/lang/reflect/Constructor;)Ljava/lang/String;

  public static java.lang.String getDescriptor(java.lang.reflect.Method);
    descriptor: (Ljava/lang/reflect/Method;)Ljava/lang/String;

  private static java.lang.String getParameters(java.lang.Class<?>[]);
    descriptor: ([Ljava/lang/Class;)Ljava/lang/String;
}

===== se.krka.kahlua.integration.processor.MethodParameterInformation =====
Compiled from "MethodParameterInformation.java"
public class se.krka.kahlua.integration.processor.MethodParameterInformation implements java.io.Serializable {
  public static final se.krka.kahlua.integration.processor.MethodParameterInformation EMPTY;
    descriptor: Lse/krka/kahlua/integration/processor/MethodParameterInformation;
  private static final long serialVersionUID;
    descriptor: J
  private final java.util.List<java.lang.String> parameterNames;
    descriptor: Ljava/util/List;
  public se.krka.kahlua.integration.processor.MethodParameterInformation(java.util.List<java.lang.String>);
    descriptor: (Ljava/util/List;)V

  public java.lang.String getName(int);
    descriptor: (I)Ljava/lang/String;

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.j2se.J2SEPlatform =====
Compiled from "J2SEPlatform.java"
public class se.krka.kahlua.j2se.J2SEPlatform implements se.krka.kahlua.vm.Platform {
  private static final se.krka.kahlua.j2se.J2SEPlatform INSTANCE;
    descriptor: Lse/krka/kahlua/j2se/J2SEPlatform;
  public se.krka.kahlua.j2se.J2SEPlatform();
    descriptor: ()V

  public static se.krka.kahlua.j2se.J2SEPlatform getInstance();
    descriptor: ()Lse/krka/kahlua/j2se/J2SEPlatform;

  public double pow(double, double);
    descriptor: (DD)D

  public se.krka.kahlua.vm.KahluaTable newTable();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public se.krka.kahlua.vm.KahluaTable newEnvironment();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public void setupEnvironment(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V

  private se.krka.kahlua.vm.KahluaThread setupWorkerThread(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaThread;

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.j2se.KahluaTableImpl$1 =====
Compiled from "KahluaTableImpl.java"
class se.krka.kahlua.j2se.KahluaTableImpl$1 implements se.krka.kahlua.vm.KahluaTableIterator {
  private java.lang.Object curKey;
    descriptor: Ljava/lang/Object;
  private java.lang.Object curValue;
    descriptor: Ljava/lang/Object;
  private int keyIndex;
    descriptor: I
  final java.lang.Object[] val$keys;
    descriptor: [Ljava/lang/Object;
  final se.krka.kahlua.j2se.KahluaTableImpl this$0;
    descriptor: Lse/krka/kahlua/j2se/KahluaTableImpl;
  se.krka.kahlua.j2se.KahluaTableImpl$1();
    descriptor: (Lse/krka/kahlua/j2se/KahluaTableImpl;[Ljava/lang/Object;)V

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public boolean advance();
    descriptor: ()Z

  public java.lang.Object getKey();
    descriptor: ()Ljava/lang/Object;

  public java.lang.Object getValue();
    descriptor: ()Ljava/lang/Object;
}

===== se.krka.kahlua.j2se.KahluaTableImpl =====
Compiled from "KahluaTableImpl.java"
public final class se.krka.kahlua.j2se.KahluaTableImpl implements se.krka.kahlua.vm.KahluaTable {
  public final java.util.Map<java.lang.Object, java.lang.Object> delegate;
    descriptor: Ljava/util/Map;
  private se.krka.kahlua.vm.KahluaTable metatable;
    descriptor: Lse/krka/kahlua/vm/KahluaTable;
  private se.krka.kahlua.vm.KahluaTable reloadReplace;
    descriptor: Lse/krka/kahlua/vm/KahluaTable;
  private static final byte SBYT_NO_SAVE;
    descriptor: B
  private static final byte SBYT_STRING;
    descriptor: B
  private static final byte SBYT_DOUBLE;
    descriptor: B
  private static final byte SBYT_TABLE;
    descriptor: B
  private static final byte SBYT_BOOLEAN;
    descriptor: B
  public se.krka.kahlua.j2se.KahluaTableImpl(java.util.Map<java.lang.Object, java.lang.Object>);
    descriptor: (Ljava/util/Map;)V

  public void setMetatable(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V

  public se.krka.kahlua.vm.KahluaTable getMetatable();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public int size();
    descriptor: ()I

  public void rawset(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)V

  public java.lang.Object rawget(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/Object;

  public void rawset(int, java.lang.Object);
    descriptor: (ILjava/lang/Object;)V

  public java.lang.String rawgetStr(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/String;

  public se.krka.kahlua.j2se.KahluaTableImpl rawgetTable(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Lse/krka/kahlua/j2se/KahluaTableImpl;

  public int rawgetInt(java.lang.Object);
    descriptor: (Ljava/lang/Object;)I

  public boolean rawgetBool(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Z

  public float rawgetFloat(java.lang.Object);
    descriptor: (Ljava/lang/Object;)F

  public float tryGetFloat(java.lang.Object, float);
    descriptor: (Ljava/lang/Object;F)F

  public java.lang.Object rawget(int);
    descriptor: (I)Ljava/lang/Object;

  public int len();
    descriptor: ()I

  public se.krka.kahlua.vm.KahluaTableIterator iterator();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTableIterator;

  public boolean isEmpty();
    descriptor: ()Z

  public void wipe();
    descriptor: ()V

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;

  public void save(java.nio.ByteBuffer);
    descriptor: (Ljava/nio/ByteBuffer;)V

  private void save(java.nio.ByteBuffer, byte, java.lang.Object) throws java.lang.RuntimeException;
    descriptor: (Ljava/nio/ByteBuffer;BLjava/lang/Object;)V

  public void save(java.io.DataOutputStream) throws java.io.IOException;
    descriptor: (Ljava/io/DataOutputStream;)V

  private void save(java.io.DataOutputStream, byte, java.lang.Object) throws java.io.IOException, java.lang.RuntimeException;
    descriptor: (Ljava/io/DataOutputStream;BLjava/lang/Object;)V

  public void load(java.nio.ByteBuffer, int);
    descriptor: (Ljava/nio/ByteBuffer;I)V

  public java.lang.Object load(java.nio.ByteBuffer, int, byte) throws java.lang.RuntimeException;
    descriptor: (Ljava/nio/ByteBuffer;IB)Ljava/lang/Object;

  public void load(java.io.DataInputStream, int) throws java.io.IOException;
    descriptor: (Ljava/io/DataInputStream;I)V

  public java.lang.Object load(java.io.DataInputStream, int, byte) throws java.io.IOException, java.lang.RuntimeException;
    descriptor: (Ljava/io/DataInputStream;IB)Ljava/lang/Object;

  public java.lang.String getString(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public se.krka.kahlua.j2se.KahluaTableImpl getRewriteTable();
    descriptor: ()Lse/krka/kahlua/j2se/KahluaTableImpl;

  public void setRewriteTable(java.lang.Object);
    descriptor: (Ljava/lang/Object;)V

  private static byte getKeyByte(java.lang.Object);
    descriptor: (Ljava/lang/Object;)B

  private static byte getValueByte(java.lang.Object);
    descriptor: (Ljava/lang/Object;)B

  public static boolean canSave(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)Z
}

===== se.krka.kahlua.j2se.MathLib =====
Compiled from "MathLib.java"
public class se.krka.kahlua.j2se.MathLib implements se.krka.kahlua.vm.JavaFunction {
  private static final int ABS;
    descriptor: I
  private static final int ACOS;
    descriptor: I
  private static final int ASIN;
    descriptor: I
  private static final int ATAN;
    descriptor: I
  private static final int ATAN2;
    descriptor: I
  private static final int CEIL;
    descriptor: I
  private static final int COS;
    descriptor: I
  private static final int COSH;
    descriptor: I
  private static final int DEG;
    descriptor: I
  private static final int EXP;
    descriptor: I
  private static final int FLOOR;
    descriptor: I
  private static final int FMOD;
    descriptor: I
  private static final int FREXP;
    descriptor: I
  private static final int LDEXP;
    descriptor: I
  private static final int LOG;
    descriptor: I
  private static final int LOG10;
    descriptor: I
  private static final int MODF;
    descriptor: I
  private static final int POW;
    descriptor: I
  private static final int RAD;
    descriptor: I
  private static final int SIN;
    descriptor: I
  private static final int SINH;
    descriptor: I
  private static final int SQRT;
    descriptor: I
  private static final int TAN;
    descriptor: I
  private static final int TANH;
    descriptor: I
  private static final int NUM_FUNCTIONS;
    descriptor: I
  private static final java.lang.String[] names;
    descriptor: [Ljava/lang/String;
  private static final se.krka.kahlua.j2se.MathLib[] functions;
    descriptor: [Lse/krka/kahlua/j2se/MathLib;
  private final int index;
    descriptor: I
  private static final double LN2_INV;
    descriptor: D
  public se.krka.kahlua.j2se.MathLib(int);
    descriptor: (I)V

  public static void register(se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)V

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int abs(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int ceil(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int floor(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public static boolean isNegative(double);
    descriptor: (D)Z

  public static double round(double);
    descriptor: (D)D

  private static int modf(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int fmod(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int cosh(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int sinh(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int tanh(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int deg(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int rad(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int acos(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int asin(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int atan(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int atan2(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int cos(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int sin(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int tan(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int sqrt(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int exp(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int pow(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int log(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int log10(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int frexp(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int ldexp(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.luaj.compiler.LuaCompiler =====
Compiled from "LuaCompiler.java"
public class se.krka.kahlua.luaj.compiler.LuaCompiler implements se.krka.kahlua.vm.JavaFunction {
  public static boolean rewriteEvents;
    descriptor: Z
  private final int index;
    descriptor: I
  private static final int LOADSTRING;
    descriptor: I
  private static final int LOADSTREAM;
    descriptor: I
  private static final java.lang.String[] names;
    descriptor: [Ljava/lang/String;
  private static final se.krka.kahlua.luaj.compiler.LuaCompiler[] functions;
    descriptor: [Lse/krka/kahlua/luaj/compiler/LuaCompiler;
  private se.krka.kahlua.luaj.compiler.LuaCompiler(int);
    descriptor: (I)V

  public static void register(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public static int loadstream(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int loadstring(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public static se.krka.kahlua.vm.LuaClosure loadis(java.io.InputStream, java.lang.String, se.krka.kahlua.vm.KahluaTable) throws java.io.IOException;
    descriptor: (Ljava/io/InputStream;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/LuaClosure;

  public static se.krka.kahlua.vm.LuaClosure loadis(java.io.Reader, java.lang.String, se.krka.kahlua.vm.KahluaTable) throws java.io.IOException;
    descriptor: (Ljava/io/Reader;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/LuaClosure;

  public static se.krka.kahlua.vm.LuaClosure loadstring(java.lang.String, java.lang.String, se.krka.kahlua.vm.KahluaTable) throws java.io.IOException;
    descriptor: (Ljava/lang/String;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/LuaClosure;

  private static se.krka.kahlua.vm.LuaClosure loadis(java.io.Reader, java.lang.String, java.lang.String, se.krka.kahlua.vm.KahluaTable) throws java.io.IOException;
    descriptor: (Ljava/io/Reader;Ljava/lang/String;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/LuaClosure;

  private static se.krka.kahlua.vm.LuaClosure loadis(java.io.InputStream, java.lang.String, java.lang.String, se.krka.kahlua.vm.KahluaTable) throws java.io.IOException;
    descriptor: (Ljava/io/InputStream;Ljava/lang/String;Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/LuaClosure;

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.profiler.DebugProfiler =====
Compiled from "DebugProfiler.java"
public class se.krka.kahlua.profiler.DebugProfiler implements se.krka.kahlua.profiler.Profiler {
  private final java.io.PrintWriter output;
    descriptor: Ljava/io/PrintWriter;
  public se.krka.kahlua.profiler.DebugProfiler(java.io.Writer);
    descriptor: (Ljava/io/Writer;)V

  public synchronized void getSample(se.krka.kahlua.profiler.Sample);
    descriptor: (Lse/krka/kahlua/profiler/Sample;)V
}

===== se.krka.kahlua.profiler.FakeStacktraceElement =====
Compiled from "FakeStacktraceElement.java"
public class se.krka.kahlua.profiler.FakeStacktraceElement implements se.krka.kahlua.profiler.StacktraceElement {
  private final java.lang.String name;
    descriptor: Ljava/lang/String;
  private final java.lang.String type;
    descriptor: Ljava/lang/String;
  public se.krka.kahlua.profiler.FakeStacktraceElement(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)V

  public java.lang.String name();
    descriptor: ()Ljava/lang/String;

  public java.lang.String type();
    descriptor: ()Ljava/lang/String;

  public boolean equals(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Z

  public int hashCode();
    descriptor: ()I

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;
}

===== se.krka.kahlua.profiler.JavaStacktraceElement =====
Compiled from "JavaStacktraceElement.java"
public class se.krka.kahlua.profiler.JavaStacktraceElement implements se.krka.kahlua.profiler.StacktraceElement {
  private final se.krka.kahlua.vm.JavaFunction javaFunction;
    descriptor: Lse/krka/kahlua/vm/JavaFunction;
  public se.krka.kahlua.profiler.JavaStacktraceElement(se.krka.kahlua.vm.JavaFunction);
    descriptor: (Lse/krka/kahlua/vm/JavaFunction;)V

  public java.lang.String name();
    descriptor: ()Ljava/lang/String;

  public java.lang.String type();
    descriptor: ()Ljava/lang/String;

  public boolean equals(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Z

  public int hashCode();
    descriptor: ()I
}

===== se.krka.kahlua.profiler.LuaStacktraceElement =====
Compiled from "LuaStacktraceElement.java"
public class se.krka.kahlua.profiler.LuaStacktraceElement implements se.krka.kahlua.profiler.StacktraceElement {
  private final int pc;
    descriptor: I
  private final se.krka.kahlua.vm.Prototype prototype;
    descriptor: Lse/krka/kahlua/vm/Prototype;
  public se.krka.kahlua.profiler.LuaStacktraceElement(int, se.krka.kahlua.vm.Prototype);
    descriptor: (ILse/krka/kahlua/vm/Prototype;)V

  public int getLine();
    descriptor: ()I

  public java.lang.String getSource();
    descriptor: ()Ljava/lang/String;

  public boolean equals(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Z

  public int hashCode();
    descriptor: ()I

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;

  public java.lang.String name();
    descriptor: ()Ljava/lang/String;

  public java.lang.String type();
    descriptor: ()Ljava/lang/String;
}

===== se.krka.kahlua.profiler.Profiler =====
Compiled from "Profiler.java"
public interface se.krka.kahlua.profiler.Profiler {
  public abstract void getSample(se.krka.kahlua.profiler.Sample);
    descriptor: (Lse/krka/kahlua/profiler/Sample;)V
}

===== se.krka.kahlua.profiler.Sample =====
Compiled from "Sample.java"
public class se.krka.kahlua.profiler.Sample {
  private final java.util.List<se.krka.kahlua.profiler.StacktraceElement> list;
    descriptor: Ljava/util/List;
  private final long time;
    descriptor: J
  public se.krka.kahlua.profiler.Sample(java.util.List<se.krka.kahlua.profiler.StacktraceElement>, long);
    descriptor: (Ljava/util/List;J)V

  public java.util.List<se.krka.kahlua.profiler.StacktraceElement> getList();
    descriptor: ()Ljava/util/List;

  public long getTime();
    descriptor: ()J
}

===== se.krka.kahlua.profiler.Sampler$1 =====
Compiled from "Sampler.java"
class se.krka.kahlua.profiler.Sampler$1 extends java.util.TimerTask {
  final se.krka.kahlua.profiler.Sampler this$0;
    descriptor: Lse/krka/kahlua/profiler/Sampler;
  se.krka.kahlua.profiler.Sampler$1(se.krka.kahlua.profiler.Sampler);
    descriptor: (Lse/krka/kahlua/profiler/Sampler;)V

  public void run();
    descriptor: ()V
}

===== se.krka.kahlua.profiler.Sampler =====
Compiled from "Sampler.java"
public class se.krka.kahlua.profiler.Sampler {
  private static final java.util.concurrent.atomic.AtomicInteger NEXT_ID;
    descriptor: Ljava/util/concurrent/atomic/AtomicInteger;
  private final se.krka.kahlua.vm.KahluaThread thread;
    descriptor: Lse/krka/kahlua/vm/KahluaThread;
  private final java.util.Timer timer;
    descriptor: Ljava/util/Timer;
  private final long period;
    descriptor: J
  private final se.krka.kahlua.profiler.Profiler profiler;
    descriptor: Lse/krka/kahlua/profiler/Profiler;
  public se.krka.kahlua.profiler.Sampler(se.krka.kahlua.vm.KahluaThread, long, se.krka.kahlua.profiler.Profiler);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;JLse/krka/kahlua/profiler/Profiler;)V

  public void start();
    descriptor: ()V

  private void appendList(java.util.List<se.krka.kahlua.profiler.StacktraceElement>, se.krka.kahlua.vm.Coroutine);
    descriptor: (Ljava/util/List;Lse/krka/kahlua/vm/Coroutine;)V

  public void stop();
    descriptor: ()V

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.profiler.StacktraceElement =====
Compiled from "StacktraceElement.java"
public interface se.krka.kahlua.profiler.StacktraceElement {
  public abstract java.lang.String name();
    descriptor: ()Ljava/lang/String;

  public abstract java.lang.String type();
    descriptor: ()Ljava/lang/String;
}

===== se.krka.kahlua.require.Loadfile =====
Compiled from "Loadfile.java"
public class se.krka.kahlua.require.Loadfile implements se.krka.kahlua.vm.JavaFunction {
  private final se.krka.kahlua.require.LuaSourceProvider luaSourceProvider;
    descriptor: Lse/krka/kahlua/require/LuaSourceProvider;
  public void install(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V

  public se.krka.kahlua.require.Loadfile(se.krka.kahlua.require.LuaSourceProvider);
    descriptor: (Lse/krka/kahlua/require/LuaSourceProvider;)V

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I
}

===== se.krka.kahlua.require.LuaSourceProvider =====
Compiled from "LuaSourceProvider.java"
public interface se.krka.kahlua.require.LuaSourceProvider {
  public abstract java.io.Reader getLuaSource(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/io/Reader;
}

===== se.krka.kahlua.require.Require$Result =====
Compiled from "Require.java"
class se.krka.kahlua.require.Require$Result {
  public final java.lang.String errorMessage;
    descriptor: Ljava/lang/String;
  public final se.krka.kahlua.require.Require$State state;
    descriptor: Lse/krka/kahlua/require/Require$State;
  public static final se.krka.kahlua.require.Require$Result LOADING;
    descriptor: Lse/krka/kahlua/require/Require$Result;
  public static final se.krka.kahlua.require.Require$Result LOADED;
    descriptor: Lse/krka/kahlua/require/Require$Result;
  private se.krka.kahlua.require.Require$Result(java.lang.String, se.krka.kahlua.require.Require$State);
    descriptor: (Ljava/lang/String;Lse/krka/kahlua/require/Require$State;)V

  public static se.krka.kahlua.require.Require$Result error(java.lang.String);
    descriptor: (Ljava/lang/String;)Lse/krka/kahlua/require/Require$Result;

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.require.Require$State =====
Compiled from "Require.java"
final class se.krka.kahlua.require.Require$State extends java.lang.Enum<se.krka.kahlua.require.Require$State> {
  public static final se.krka.kahlua.require.Require$State LOADING;
    descriptor: Lse/krka/kahlua/require/Require$State;
  public static final se.krka.kahlua.require.Require$State LOADED;
    descriptor: Lse/krka/kahlua/require/Require$State;
  public static final se.krka.kahlua.require.Require$State BROKEN;
    descriptor: Lse/krka/kahlua/require/Require$State;
  private static final se.krka.kahlua.require.Require$State[] $VALUES;
    descriptor: [Lse/krka/kahlua/require/Require$State;
  public static se.krka.kahlua.require.Require$State[] values();
    descriptor: ()[Lse/krka/kahlua/require/Require$State;

  public static se.krka.kahlua.require.Require$State valueOf(java.lang.String);
    descriptor: (Ljava/lang/String;)Lse/krka/kahlua/require/Require$State;

  private se.krka.kahlua.require.Require$State();
    descriptor: (Ljava/lang/String;I)V

  private static se.krka.kahlua.require.Require$State[] $values();
    descriptor: ()[Lse/krka/kahlua/require/Require$State;

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.require.Require =====
Compiled from "Require.java"
public class se.krka.kahlua.require.Require implements se.krka.kahlua.vm.JavaFunction {
  private final se.krka.kahlua.require.LuaSourceProvider luaSourceProvider;
    descriptor: Lse/krka/kahlua/require/LuaSourceProvider;
  public void install(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V

  public se.krka.kahlua.require.Require(se.krka.kahlua.require.LuaSourceProvider);
    descriptor: (Lse/krka/kahlua/require/LuaSourceProvider;)V

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private void error(java.util.Map<java.lang.String, se.krka.kahlua.require.Require$Result>, java.lang.String, java.lang.String);
    descriptor: (Ljava/util/Map;Ljava/lang/String;Ljava/lang/String;)V

  private void setState(java.util.Map<java.lang.String, se.krka.kahlua.require.Require$Result>, java.lang.String, se.krka.kahlua.require.Require$Result);
    descriptor: (Ljava/util/Map;Ljava/lang/String;Lse/krka/kahlua/require/Require$Result;)V
}

===== se.krka.kahlua.stdlib.BaseLib =====
Compiled from "BaseLib.java"
public final class se.krka.kahlua.stdlib.BaseLib implements se.krka.kahlua.vm.JavaFunction {
  private static final java.lang.Runtime RUNTIME;
    descriptor: Ljava/lang/Runtime;
  private static final int PCALL;
    descriptor: I
  private static final int PRINT;
    descriptor: I
  private static final int SELECT;
    descriptor: I
  private static final int TYPE;
    descriptor: I
  private static final int TOSTRING;
    descriptor: I
  private static final int TONUMBER;
    descriptor: I
  private static final int GETMETATABLE;
    descriptor: I
  private static final int SETMETATABLE;
    descriptor: I
  private static final int ERROR;
    descriptor: I
  private static final int UNPACK;
    descriptor: I
  private static final int SETFENV;
    descriptor: I
  private static final int GETFENV;
    descriptor: I
  private static final int RAWEQUAL;
    descriptor: I
  private static final int RAWSET;
    descriptor: I
  private static final int RAWGET;
    descriptor: I
  private static final int COLLECTGARBAGE;
    descriptor: I
  private static final int DEBUGSTACKTRACE;
    descriptor: I
  private static final int BYTECODELOADER;
    descriptor: I
  private static final int NUM_FUNCTIONS;
    descriptor: I
  private static final java.lang.String[] names;
    descriptor: [Ljava/lang/String;
  private static final java.lang.Object DOUBLE_ONE;
    descriptor: Ljava/lang/Object;
  private static final se.krka.kahlua.stdlib.BaseLib[] functions;
    descriptor: [Lse/krka/kahlua/stdlib/BaseLib;
  private final int index;
    descriptor: I
  private static java.util.function.Consumer<java.lang.String> printCallback;
    descriptor: Ljava/util/function/Consumer;
  public se.krka.kahlua.stdlib.BaseLib(int);
    descriptor: (I)V

  public static void register(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int debugstacktrace(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int rawget(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int rawset(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int rawequal(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int setfenv(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int getfenv(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int unpack(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int error(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public static int pcall(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int print(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public static void setPrintCallback(java.util.function.Consumer<java.lang.String>);
    descriptor: (Ljava/util/function/Consumer;)V

  private static int select(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int getmetatable(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int setmetatable(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public static void setmetatable(se.krka.kahlua.vm.KahluaThread, java.lang.Object, se.krka.kahlua.vm.KahluaTable, boolean);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Ljava/lang/Object;Lse/krka/kahlua/vm/KahluaTable;Z)V

  private static int type(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int tostring(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int tonumber(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public static int collectgarbage(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static java.lang.Double toKiloBytes(long);
    descriptor: (J)Ljava/lang/Double;

  private static int bytecodeloader(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public static boolean luaEquals(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)Z

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.stdlib.CoroutineLib =====
Compiled from "CoroutineLib.java"
public class se.krka.kahlua.stdlib.CoroutineLib implements se.krka.kahlua.vm.JavaFunction {
  private static final int CREATE;
    descriptor: I
  private static final int RESUME;
    descriptor: I
  private static final int YIELD;
    descriptor: I
  private static final int STATUS;
    descriptor: I
  private static final int RUNNING;
    descriptor: I
  private static final int NUM_FUNCTIONS;
    descriptor: I
  private static final java.lang.String[] names;
    descriptor: [Ljava/lang/String;
  private static final java.lang.Class<?> COROUTINE_CLASS;
    descriptor: Ljava/lang/Class;
  private final int index;
    descriptor: I
  private static final se.krka.kahlua.stdlib.CoroutineLib[] functions;
    descriptor: [Lse/krka/kahlua/stdlib/CoroutineLib;
  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;

  public se.krka.kahlua.stdlib.CoroutineLib(int);
    descriptor: (I)V

  public static void register(se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)V

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int running(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int status(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int resume(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int yield_int(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int create(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private se.krka.kahlua.vm.LuaClosure getFunction(se.krka.kahlua.vm.LuaCallFrame, java.lang.String);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;Ljava/lang/String;)Lse/krka/kahlua/vm/LuaClosure;

  private se.krka.kahlua.vm.Coroutine getCoroutine(se.krka.kahlua.vm.LuaCallFrame, java.lang.String);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;Ljava/lang/String;)Lse/krka/kahlua/vm/Coroutine;

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.stdlib.OsLib =====
Compiled from "OsLib.java"
public class se.krka.kahlua.stdlib.OsLib implements se.krka.kahlua.vm.JavaFunction {
  private static final int DATE;
    descriptor: I
  private static final int DIFFTIME;
    descriptor: I
  private static final int TIME;
    descriptor: I
  private static final int NUM_FUNCS;
    descriptor: I
  private static final java.lang.String[] funcnames;
    descriptor: [Ljava/lang/String;
  private static final se.krka.kahlua.stdlib.OsLib[] funcs;
    descriptor: [Lse/krka/kahlua/stdlib/OsLib;
  private static final java.lang.String TABLE_FORMAT;
    descriptor: Ljava/lang/String;
  private static final java.lang.String DEFAULT_FORMAT;
    descriptor: Ljava/lang/String;
  private static final java.lang.String YEAR;
    descriptor: Ljava/lang/String;
  private static final java.lang.String MONTH;
    descriptor: Ljava/lang/String;
  private static final java.lang.String DAY;
    descriptor: Ljava/lang/String;
  private static final java.lang.String HOUR;
    descriptor: Ljava/lang/String;
  private static final java.lang.String MIN;
    descriptor: Ljava/lang/String;
  private static final java.lang.String SEC;
    descriptor: Ljava/lang/String;
  private static final java.lang.String WDAY;
    descriptor: Ljava/lang/String;
  private static final java.lang.String YDAY;
    descriptor: Ljava/lang/String;
  private static final java.lang.Object MILLISECOND;
    descriptor: Ljava/lang/Object;
  private static final java.util.TimeZone tzone;
    descriptor: Ljava/util/TimeZone;
  public static final int TIME_DIVIDEND;
    descriptor: I
  public static final double TIME_DIVIDEND_INVERTED;
    descriptor: D
  private static final int MILLIS_PER_DAY;
    descriptor: I
  private static final int MILLIS_PER_WEEK;
    descriptor: I
  private final int methodId;
    descriptor: I
  private static final java.lang.String[] shortDayNames;
    descriptor: [Ljava/lang/String;
  private static final java.lang.String[] longDayNames;
    descriptor: [Ljava/lang/String;
  private static final java.lang.String[] shortMonthNames;
    descriptor: [Ljava/lang/String;
  private static final java.lang.String[] longMonthNames;
    descriptor: [Ljava/lang/String;
  public static void register(se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)V

  private se.krka.kahlua.stdlib.OsLib(int);
    descriptor: (I)V

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int time(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int difftime(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int date(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public static java.lang.Object getdate(java.lang.String, se.krka.kahlua.vm.Platform);
    descriptor: (Ljava/lang/String;Lse/krka/kahlua/vm/Platform;)Ljava/lang/Object;

  public static java.lang.Object getdate(java.lang.String, long, se.krka.kahlua.vm.Platform);
    descriptor: (Ljava/lang/String;JLse/krka/kahlua/vm/Platform;)Ljava/lang/Object;

  public static java.lang.String formatTime(java.lang.String, java.util.Calendar);
    descriptor: (Ljava/lang/String;Ljava/util/Calendar;)Ljava/lang/String;

  private static java.lang.String format2Digits(int);
    descriptor: (I)Ljava/lang/String;

  private static java.lang.String strftime(char, java.util.Calendar);
    descriptor: (CLjava/util/Calendar;)Ljava/lang/String;

  public static se.krka.kahlua.vm.KahluaTable getTableFromDate(java.util.Calendar, se.krka.kahlua.vm.Platform);
    descriptor: (Ljava/util/Calendar;Lse/krka/kahlua/vm/Platform;)Lse/krka/kahlua/vm/KahluaTable;

  public static java.util.Date getDateFromTable(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)Ljava/util/Date;

  public static int getDayOfYear(java.util.Calendar);
    descriptor: (Ljava/util/Calendar;)I

  public static int getWeekOfYear(java.util.Calendar, boolean, boolean);
    descriptor: (Ljava/util/Calendar;ZZ)I

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.stdlib.RandomLib =====
Compiled from "RandomLib.java"
public class se.krka.kahlua.stdlib.RandomLib implements se.krka.kahlua.vm.JavaFunction {
  private static final java.lang.Class<?> RANDOM_CLASS;
    descriptor: Ljava/lang/Class;
  private static final int RANDOM;
    descriptor: I
  private static final int RANDOMSEED;
    descriptor: I
  private static final int NEWRANDOM;
    descriptor: I
  private static final int NUM_FUNCTIONS;
    descriptor: I
  private static final java.lang.String[] names;
    descriptor: [Ljava/lang/String;
  private static final se.krka.kahlua.stdlib.RandomLib[] functions;
    descriptor: [Lse/krka/kahlua/stdlib/RandomLib;
  private static final se.krka.kahlua.stdlib.RandomLib NEWRANDOM_FUN;
    descriptor: Lse/krka/kahlua/stdlib/RandomLib;
  private final int index;
    descriptor: I
  public se.krka.kahlua.stdlib.RandomLib(int);
    descriptor: (I)V

  public static void register(se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)V

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int randomSeed(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int random(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private java.util.Random getRandom(se.krka.kahlua.vm.LuaCallFrame, java.lang.String);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;Ljava/lang/String;)Ljava/util/Random;

  private int newRandom(se.krka.kahlua.vm.LuaCallFrame);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;)I

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.stdlib.StringLib$Allocations =====
Compiled from "StringLib.java"
final class se.krka.kahlua.stdlib.StringLib$Allocations implements java.lang.AutoCloseable {
  private static final int TRIM_THRESHOLD;
    descriptor: I
  final java.util.ArrayList<se.krka.kahlua.stdlib.StringLib$MatchState> matchState;
    descriptor: Ljava/util/ArrayList;
  final java.util.ArrayList<se.krka.kahlua.stdlib.StringLib$StringPointer> stringPointer;
    descriptor: Ljava/util/ArrayList;
  private se.krka.kahlua.stdlib.StringLib$Allocations();
    descriptor: ()V

  se.krka.kahlua.stdlib.StringLib$MatchState allocMatchState();
    descriptor: ()Lse/krka/kahlua/stdlib/StringLib$MatchState;

  se.krka.kahlua.stdlib.StringLib$StringPointer allocStringPointer();
    descriptor: ()Lse/krka/kahlua/stdlib/StringLib$StringPointer;

  void release();
    descriptor: ()V

  public void close() throws java.lang.Exception;
    descriptor: ()V
}

===== se.krka.kahlua.stdlib.StringLib$MatchState$Capture =====
Compiled from "StringLib.java"
public class se.krka.kahlua.stdlib.StringLib$MatchState$Capture {
  public se.krka.kahlua.stdlib.StringLib$StringPointer init;
    descriptor: Lse/krka/kahlua/stdlib/StringLib$StringPointer;
  public int len;
    descriptor: I
  public se.krka.kahlua.stdlib.StringLib$MatchState$Capture();
    descriptor: ()V
}

===== se.krka.kahlua.stdlib.StringLib$MatchState =====
Compiled from "StringLib.java"
public class se.krka.kahlua.stdlib.StringLib$MatchState {
  se.krka.kahlua.stdlib.StringLib$Allocations allocations;
    descriptor: Lse/krka/kahlua/stdlib/StringLib$Allocations;
  public se.krka.kahlua.vm.LuaCallFrame callFrame;
    descriptor: Lse/krka/kahlua/vm/LuaCallFrame;
  public se.krka.kahlua.stdlib.StringLib$StringPointer srcInit;
    descriptor: Lse/krka/kahlua/stdlib/StringLib$StringPointer;
  public int endIndex;
    descriptor: I
  public final se.krka.kahlua.stdlib.StringLib$MatchState$Capture[] capture;
    descriptor: [Lse/krka/kahlua/stdlib/StringLib$MatchState$Capture;
  public int level;
    descriptor: I
  se.krka.kahlua.stdlib.StringLib$MatchState();
    descriptor: ()V

  public se.krka.kahlua.stdlib.StringLib$MatchState set(se.krka.kahlua.vm.LuaCallFrame, se.krka.kahlua.stdlib.StringLib$StringPointer, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;Lse/krka/kahlua/stdlib/StringLib$StringPointer;I)Lse/krka/kahlua/stdlib/StringLib$MatchState;

  public java.lang.Object getCapture(int);
    descriptor: (I)Ljava/lang/Object;
}

===== se.krka.kahlua.stdlib.StringLib$StringPointer =====
Compiled from "StringLib.java"
public class se.krka.kahlua.stdlib.StringLib$StringPointer {
  se.krka.kahlua.stdlib.StringLib$Allocations allocations;
    descriptor: Lse/krka/kahlua/stdlib/StringLib$Allocations;
  private java.lang.String string;
    descriptor: Ljava/lang/String;
  private int index;
    descriptor: I
  public se.krka.kahlua.stdlib.StringLib$StringPointer();
    descriptor: ()V

  public se.krka.kahlua.stdlib.StringLib$StringPointer set(java.lang.String);
    descriptor: (Ljava/lang/String;)Lse/krka/kahlua/stdlib/StringLib$StringPointer;

  public se.krka.kahlua.stdlib.StringLib$StringPointer set(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)Lse/krka/kahlua/stdlib/StringLib$StringPointer;

  public se.krka.kahlua.stdlib.StringLib$StringPointer getClone();
    descriptor: ()Lse/krka/kahlua/stdlib/StringLib$StringPointer;

  public int getIndex();
    descriptor: ()I

  public void setIndex(int);
    descriptor: (I)V

  public java.lang.String getString();
    descriptor: ()Ljava/lang/String;

  public int getStringLength();
    descriptor: ()I

  public int getStringLength(int);
    descriptor: (I)I

  public java.lang.String getStringSubString(int);
    descriptor: (I)Ljava/lang/String;

  public char getChar();
    descriptor: ()C

  public char getChar(int);
    descriptor: (I)C

  public int length();
    descriptor: ()I

  public int postIncrStringI(int);
    descriptor: (I)I

  public int preIncrStringI(int);
    descriptor: (I)I

  public char postIncrString(int);
    descriptor: (I)C

  public int compareTo(se.krka.kahlua.stdlib.StringLib$StringPointer, int);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$StringPointer;I)I
}

===== se.krka.kahlua.stdlib.StringLib =====
Compiled from "StringLib.java"
public final class se.krka.kahlua.stdlib.StringLib implements se.krka.kahlua.vm.JavaFunction {
  private static final int SUB;
    descriptor: I
  private static final int CHAR;
    descriptor: I
  private static final int BYTE;
    descriptor: I
  private static final int LOWER;
    descriptor: I
  private static final int UPPER;
    descriptor: I
  private static final int REVERSE;
    descriptor: I
  private static final int FORMAT;
    descriptor: I
  private static final int FIND;
    descriptor: I
  private static final int MATCH;
    descriptor: I
  private static final int GSUB;
    descriptor: I
  private static final int TRIM;
    descriptor: I
  private static final int SPLIT;
    descriptor: I
  private static final int SORT;
    descriptor: I
  private static final int CONTAINS;
    descriptor: I
  private static final int NUM_FUNCTIONS;
    descriptor: I
  private static final boolean[] SPECIALS;
    descriptor: [Z
  private static final int LUA_MAXCAPTURES;
    descriptor: I
  private static final char L_ESC;
    descriptor: C
  private static final int CAP_UNFINISHED;
    descriptor: I
  private static final int CAP_POSITION;
    descriptor: I
  private static final java.lang.String[] names;
    descriptor: [Ljava/lang/String;
  private static final se.krka.kahlua.stdlib.StringLib[] functions;
    descriptor: [Lse/krka/kahlua/stdlib/StringLib;
  private static final java.lang.Class<?> STRING_CLASS;
    descriptor: Ljava/lang/Class;
  private final int methodId;
    descriptor: I
  private static final char[] digits;
    descriptor: [C
  private static final int STRING_POINTER_POOL_LOADING;
    descriptor: I
  private static final int STRING_POINTER_POOL_RUNTIME;
    descriptor: I
  private static final int MATCH_STATE_POOL_SIZE;
    descriptor: I
  private static final int ALLOCATIONS_POOL_SIZE;
    descriptor: I
  private static final zombie.popman.ObjectPool<se.krka.kahlua.stdlib.StringLib$MatchState> s_MatchStatePool;
    descriptor: Lzombie/popman/ObjectPool;
  private static final zombie.popman.ObjectPool<se.krka.kahlua.stdlib.StringLib$StringPointer> s_StringPointerPool;
    descriptor: Lzombie/popman/ObjectPool;
  private static final zombie.popman.ObjectPool<se.krka.kahlua.stdlib.StringLib$Allocations> s_AllocationsPool;
    descriptor: Lzombie/popman/ObjectPool;
  public se.krka.kahlua.stdlib.StringLib(int);
    descriptor: (I)V

  public static void register(se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)V

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private long unsigned(long);
    descriptor: (J)J

  private int format(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private void append(java.lang.StringBuilder, java.lang.String, int, int);
    descriptor: (Ljava/lang/StringBuilder;Ljava/lang/String;II)V

  private void extend(java.lang.StringBuilder, int, char);
    descriptor: (Ljava/lang/StringBuilder;IC)V

  private void stringBufferUpperCase(java.lang.StringBuilder, int);
    descriptor: (Ljava/lang/StringBuilder;I)V

  private static void stringBufferAppend(java.lang.StringBuilder, double, int, boolean, int);
    descriptor: (Ljava/lang/StringBuilder;DIZI)V

  private void appendPrecisionNumber(java.lang.StringBuilder, double, int, boolean);
    descriptor: (Ljava/lang/StringBuilder;DIZ)V

  private void appendSignificantNumber(java.lang.StringBuilder, double, int, boolean);
    descriptor: (Ljava/lang/StringBuilder;DIZ)V

  private void appendScientificNumber(java.lang.StringBuilder, double, int, boolean, boolean);
    descriptor: (Ljava/lang/StringBuilder;DIZZ)V

  private java.lang.String getStringArg(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)Ljava/lang/String;

  private java.lang.String getStringArg(se.krka.kahlua.vm.LuaCallFrame, int, java.lang.String);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;ILjava/lang/String;)Ljava/lang/String;

  private java.lang.Double getDoubleArg(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)Ljava/lang/Double;

  private java.lang.Double getDoubleArg(se.krka.kahlua.vm.LuaCallFrame, int, java.lang.String);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;ILjava/lang/String;)Ljava/lang/Double;

  private int lower(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int upper(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int contains(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int reverse(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int stringByte(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int nullDefault(int, java.lang.Double);
    descriptor: (ILjava/lang/Double;)I

  private int stringChar(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int sub(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public static double roundToPrecision(double, int);
    descriptor: (DI)D

  public static double roundToSignificantNumbers(double, int);
    descriptor: (DI)D

  private static java.lang.Object push_onecapture(se.krka.kahlua.stdlib.StringLib$MatchState, int, se.krka.kahlua.stdlib.StringLib$StringPointer, se.krka.kahlua.stdlib.StringLib$StringPointer);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$MatchState;ILse/krka/kahlua/stdlib/StringLib$StringPointer;Lse/krka/kahlua/stdlib/StringLib$StringPointer;)Ljava/lang/Object;

  private static int push_captures(se.krka.kahlua.stdlib.StringLib$MatchState, se.krka.kahlua.stdlib.StringLib$StringPointer, se.krka.kahlua.stdlib.StringLib$StringPointer);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$MatchState;Lse/krka/kahlua/stdlib/StringLib$StringPointer;Lse/krka/kahlua/stdlib/StringLib$StringPointer;)I

  private static boolean noSpecialChars(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public static void onLoadingFinished();
    descriptor: ()V

  private static int findAux(se.krka.kahlua.vm.LuaCallFrame, boolean);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;Z)I

  private static int findAuxInner(se.krka.kahlua.stdlib.StringLib$Allocations, se.krka.kahlua.vm.LuaCallFrame, boolean);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$Allocations;Lse/krka/kahlua/vm/LuaCallFrame;Z)I

  private static se.krka.kahlua.stdlib.StringLib$StringPointer startCapture(se.krka.kahlua.stdlib.StringLib$MatchState, se.krka.kahlua.stdlib.StringLib$StringPointer, se.krka.kahlua.stdlib.StringLib$StringPointer, int);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$MatchState;Lse/krka/kahlua/stdlib/StringLib$StringPointer;Lse/krka/kahlua/stdlib/StringLib$StringPointer;I)Lse/krka/kahlua/stdlib/StringLib$StringPointer;

  private static int captureToClose(se.krka.kahlua.stdlib.StringLib$MatchState);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$MatchState;)I

  private static se.krka.kahlua.stdlib.StringLib$StringPointer endCapture(se.krka.kahlua.stdlib.StringLib$MatchState, se.krka.kahlua.stdlib.StringLib$StringPointer, se.krka.kahlua.stdlib.StringLib$StringPointer);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$MatchState;Lse/krka/kahlua/stdlib/StringLib$StringPointer;Lse/krka/kahlua/stdlib/StringLib$StringPointer;)Lse/krka/kahlua/stdlib/StringLib$StringPointer;

  private static int checkCapture(se.krka.kahlua.stdlib.StringLib$MatchState, int);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$MatchState;I)I

  private static se.krka.kahlua.stdlib.StringLib$StringPointer matchCapture(se.krka.kahlua.stdlib.StringLib$MatchState, se.krka.kahlua.stdlib.StringLib$StringPointer, int);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$MatchState;Lse/krka/kahlua/stdlib/StringLib$StringPointer;I)Lse/krka/kahlua/stdlib/StringLib$StringPointer;

  private static se.krka.kahlua.stdlib.StringLib$StringPointer matchBalance(se.krka.kahlua.stdlib.StringLib$MatchState, se.krka.kahlua.stdlib.StringLib$StringPointer, se.krka.kahlua.stdlib.StringLib$StringPointer);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$MatchState;Lse/krka/kahlua/stdlib/StringLib$StringPointer;Lse/krka/kahlua/stdlib/StringLib$StringPointer;)Lse/krka/kahlua/stdlib/StringLib$StringPointer;

  private static se.krka.kahlua.stdlib.StringLib$StringPointer classEnd(se.krka.kahlua.stdlib.StringLib$StringPointer);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$StringPointer;)Lse/krka/kahlua/stdlib/StringLib$StringPointer;

  private static boolean singleMatch(char, se.krka.kahlua.stdlib.StringLib$StringPointer, se.krka.kahlua.stdlib.StringLib$StringPointer);
    descriptor: (CLse/krka/kahlua/stdlib/StringLib$StringPointer;Lse/krka/kahlua/stdlib/StringLib$StringPointer;)Z

  private static se.krka.kahlua.stdlib.StringLib$StringPointer minExpand(se.krka.kahlua.stdlib.StringLib$MatchState, se.krka.kahlua.stdlib.StringLib$StringPointer, se.krka.kahlua.stdlib.StringLib$StringPointer, se.krka.kahlua.stdlib.StringLib$StringPointer);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$MatchState;Lse/krka/kahlua/stdlib/StringLib$StringPointer;Lse/krka/kahlua/stdlib/StringLib$StringPointer;Lse/krka/kahlua/stdlib/StringLib$StringPointer;)Lse/krka/kahlua/stdlib/StringLib$StringPointer;

  private static se.krka.kahlua.stdlib.StringLib$StringPointer maxExpand(se.krka.kahlua.stdlib.StringLib$MatchState, se.krka.kahlua.stdlib.StringLib$StringPointer, se.krka.kahlua.stdlib.StringLib$StringPointer, se.krka.kahlua.stdlib.StringLib$StringPointer);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$MatchState;Lse/krka/kahlua/stdlib/StringLib$StringPointer;Lse/krka/kahlua/stdlib/StringLib$StringPointer;Lse/krka/kahlua/stdlib/StringLib$StringPointer;)Lse/krka/kahlua/stdlib/StringLib$StringPointer;

  private static boolean matchBracketClass(char, se.krka.kahlua.stdlib.StringLib$StringPointer, se.krka.kahlua.stdlib.StringLib$StringPointer);
    descriptor: (CLse/krka/kahlua/stdlib/StringLib$StringPointer;Lse/krka/kahlua/stdlib/StringLib$StringPointer;)Z

  private static se.krka.kahlua.stdlib.StringLib$StringPointer match(se.krka.kahlua.stdlib.StringLib$MatchState, se.krka.kahlua.stdlib.StringLib$StringPointer, se.krka.kahlua.stdlib.StringLib$StringPointer);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$MatchState;Lse/krka/kahlua/stdlib/StringLib$StringPointer;Lse/krka/kahlua/stdlib/StringLib$StringPointer;)Lse/krka/kahlua/stdlib/StringLib$StringPointer;

  private static boolean matchClass(char, char);
    descriptor: (CC)Z

  private static boolean isPunct(char);
    descriptor: (C)Z

  private static boolean isSpace(char);
    descriptor: (C)Z

  private static boolean isControl(char);
    descriptor: (C)Z

  private static boolean isHex(char);
    descriptor: (C)Z

  private static int gsub(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int gsub(se.krka.kahlua.stdlib.StringLib$Allocations, se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$Allocations;Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int trim(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int split(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int sort(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static void addValue(se.krka.kahlua.stdlib.StringLib$MatchState, java.lang.Object, java.lang.StringBuilder, se.krka.kahlua.stdlib.StringLib$StringPointer, se.krka.kahlua.stdlib.StringLib$StringPointer);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$MatchState;Ljava/lang/Object;Ljava/lang/StringBuilder;Lse/krka/kahlua/stdlib/StringLib$StringPointer;Lse/krka/kahlua/stdlib/StringLib$StringPointer;)V

  private static java.lang.String addString(se.krka.kahlua.stdlib.StringLib$MatchState, java.lang.String, se.krka.kahlua.stdlib.StringLib$StringPointer, se.krka.kahlua.stdlib.StringLib$StringPointer);
    descriptor: (Lse/krka/kahlua/stdlib/StringLib$MatchState;Ljava/lang/String;Lse/krka/kahlua/stdlib/StringLib$StringPointer;Lse/krka/kahlua/stdlib/StringLib$StringPointer;)Ljava/lang/String;

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.stdlib.TableLib =====
Compiled from "TableLib.java"
public final class se.krka.kahlua.stdlib.TableLib implements se.krka.kahlua.vm.JavaFunction {
  private static final int CONCAT;
    descriptor: I
  private static final int INSERT;
    descriptor: I
  private static final int REMOVE;
    descriptor: I
  private static final int NEWARRAY;
    descriptor: I
  private static final int PAIRS;
    descriptor: I
  private static final int ISEMPTY;
    descriptor: I
  private static final int WIPE;
    descriptor: I
  private static final int IPAIRS;
    descriptor: I
  private static final int NUM_FUNCTIONS;
    descriptor: I
  private static final java.lang.String[] names;
    descriptor: [Ljava/lang/String;
  private static final se.krka.kahlua.stdlib.TableLib[] functions;
    descriptor: [Lse/krka/kahlua/stdlib/TableLib;
  private final int index;
    descriptor: I
  private static final se.krka.kahlua.vm.JavaFunction ipairs_iterator;
    descriptor: Lse/krka/kahlua/vm/JavaFunction;
  public se.krka.kahlua.stdlib.TableLib(int);
    descriptor: (I)V

  public static void register(se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)V

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int wipe(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int isempty(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int pairs(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int ipairs(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int newarray(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static int concat(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public static void insert(se.krka.kahlua.vm.KahluaThread, se.krka.kahlua.vm.KahluaTable, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)V

  public static void append(se.krka.kahlua.vm.KahluaThread, se.krka.kahlua.vm.KahluaTable, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)V

  public static void rawappend(se.krka.kahlua.vm.KahluaTable, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)V

  public static void insert(se.krka.kahlua.vm.KahluaThread, se.krka.kahlua.vm.KahluaTable, int, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Lse/krka/kahlua/vm/KahluaTable;ILjava/lang/Object;)V

  public static void rawinsert(se.krka.kahlua.vm.KahluaTable, int, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;ILjava/lang/Object;)V

  private static int insert(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public static java.lang.Object remove(se.krka.kahlua.vm.KahluaThread, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Lse/krka/kahlua/vm/KahluaTable;)Ljava/lang/Object;

  public static java.lang.Object remove(se.krka.kahlua.vm.KahluaThread, se.krka.kahlua.vm.KahluaTable, int);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread;Lse/krka/kahlua/vm/KahluaTable;I)Ljava/lang/Object;

  private static int remove(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private static se.krka.kahlua.vm.KahluaTable getTable(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)Lse/krka/kahlua/vm/KahluaTable;

  private static int lambda$static$0(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.test.UserdataArray =====
Compiled from "UserdataArray.java"
public class se.krka.kahlua.test.UserdataArray implements se.krka.kahlua.vm.JavaFunction {
  private static final int LENGTH;
    descriptor: I
  private static final int INDEX;
    descriptor: I
  private static final int NEWINDEX;
    descriptor: I
  private static final int NEW;
    descriptor: I
  private static final int PUSH;
    descriptor: I
  private static final java.lang.Class<?> VECTOR_CLASS;
    descriptor: Ljava/lang/Class;
  private static se.krka.kahlua.vm.KahluaTable metatable;
    descriptor: Lse/krka/kahlua/vm/KahluaTable;
  private final int index;
    descriptor: I
  public static synchronized void register(se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)V

  private se.krka.kahlua.test.UserdataArray(int);
    descriptor: (I)V

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int push(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int newVector(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int newindex(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int index(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  private int length(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.threading.BlockingKahluaThread$1 =====
Compiled from "BlockingKahluaThread.java"
class se.krka.kahlua.threading.BlockingKahluaThread$1 implements java.lang.Runnable {
  final se.krka.kahlua.threading.BlockingKahluaThread val$state;
    descriptor: Lse/krka/kahlua/threading/BlockingKahluaThread;
  final se.krka.kahlua.vm.LuaClosure val$c;
    descriptor: Lse/krka/kahlua/vm/LuaClosure;
  final java.util.concurrent.atomic.AtomicInteger val$counter;
    descriptor: Ljava/util/concurrent/atomic/AtomicInteger;
  se.krka.kahlua.threading.BlockingKahluaThread$1();
    descriptor: (Lse/krka/kahlua/threading/BlockingKahluaThread;Lse/krka/kahlua/vm/LuaClosure;Ljava/util/concurrent/atomic/AtomicInteger;)V

  public void run();
    descriptor: ()V
}

===== se.krka.kahlua.threading.BlockingKahluaThread =====
Compiled from "BlockingKahluaThread.java"
public class se.krka.kahlua.threading.BlockingKahluaThread extends se.krka.kahlua.vm.KahluaThread {
  private final java.util.concurrent.locks.Lock lock;
    descriptor: Ljava/util/concurrent/locks/Lock;
  public se.krka.kahlua.threading.BlockingKahluaThread(se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)V

  public se.krka.kahlua.threading.BlockingKahluaThread(java.io.PrintStream, se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/io/PrintStream;Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)V

  private void lock();
    descriptor: ()V

  private void unlock();
    descriptor: ()V

  public int call(int);
    descriptor: (I)I

  public int pcall(int);
    descriptor: (I)I

  public java.lang.Object[] pcall(java.lang.Object);
    descriptor: (Ljava/lang/Object;)[Ljava/lang/Object;

  public final java.lang.Object[] pcall(java.lang.Object, java.lang.Object[]);
    descriptor: (Ljava/lang/Object;[Ljava/lang/Object;)[Ljava/lang/Object;

  public java.lang.Object call(java.lang.Object, java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;

  public java.lang.Object call(java.lang.Object, java.lang.Object[]);
    descriptor: (Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;

  public se.krka.kahlua.vm.KahluaTable getEnvironment();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public java.lang.Object getMetaOp(java.lang.Object, java.lang.String);
    descriptor: (Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/Object;

  public java.lang.Object getmetatable(java.lang.Object, boolean);
    descriptor: (Ljava/lang/Object;Z)Ljava/lang/Object;

  public void setmetatable(java.lang.Object, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/lang/Object;Lse/krka/kahlua/vm/KahluaTable;)V

  public java.lang.Object tableget(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;

  public void tableSet(java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V

  static void main(java.lang.String[]) throws java.io.IOException, java.lang.InterruptedException;
    descriptor: ([Ljava/lang/String;)V
}

===== se.krka.kahlua.threading.VerifiedSingleKahluaThread =====
Compiled from "VerifiedSingleKahluaThread.java"
public class se.krka.kahlua.threading.VerifiedSingleKahluaThread extends se.krka.kahlua.vm.KahluaThread {
  private final java.util.concurrent.locks.Lock lock;
    descriptor: Ljava/util/concurrent/locks/Lock;
  public se.krka.kahlua.threading.VerifiedSingleKahluaThread(se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)V

  public se.krka.kahlua.threading.VerifiedSingleKahluaThread(java.io.PrintStream, se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/io/PrintStream;Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)V

  private void lock();
    descriptor: ()V

  private void unlock();
    descriptor: ()V

  public int call(int);
    descriptor: (I)I

  public int pcall(int);
    descriptor: (I)I

  public java.lang.Object[] pcall(java.lang.Object);
    descriptor: (Ljava/lang/Object;)[Ljava/lang/Object;

  public final java.lang.Object[] pcall(java.lang.Object, java.lang.Object[]);
    descriptor: (Ljava/lang/Object;[Ljava/lang/Object;)[Ljava/lang/Object;

  public void setmetatable(java.lang.Object, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/lang/Object;Lse/krka/kahlua/vm/KahluaTable;)V

  public java.lang.Object call(java.lang.Object, java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;

  public java.lang.Object call(java.lang.Object, java.lang.Object[]);
    descriptor: (Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;

  public se.krka.kahlua.vm.KahluaTable getEnvironment();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public java.lang.Object getMetaOp(java.lang.Object, java.lang.String);
    descriptor: (Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/Object;

  public java.lang.Object getmetatable(java.lang.Object, boolean);
    descriptor: (Ljava/lang/Object;Z)Ljava/lang/Object;

  public java.lang.Object tableget(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;

  public void tableSet(java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V
}

===== se.krka.kahlua.Version =====
Compiled from "Version.java"
public class se.krka.kahlua.Version {
  public static final java.lang.String LUA_VERSION;
    descriptor: Ljava/lang/String;
  public static final java.lang.String KAHLUA_MAJOR;
    descriptor: Ljava/lang/String;
  public static final java.lang.String KAHLUA_MINOR;
    descriptor: Ljava/lang/String;
  public static final java.lang.String KAHLUA_FIX;
    descriptor: Ljava/lang/String;
  public static final java.lang.String VERSION;
    descriptor: Ljava/lang/String;
  public se.krka.kahlua.Version();
    descriptor: ()V
}

===== se.krka.kahlua.vm.Coroutine =====
Compiled from "Coroutine.java"
public final class se.krka.kahlua.vm.Coroutine {
  private final se.krka.kahlua.vm.Platform platform;
    descriptor: Lse/krka/kahlua/vm/Platform;
  private se.krka.kahlua.vm.KahluaThread thread;
    descriptor: Lse/krka/kahlua/vm/KahluaThread;
  private se.krka.kahlua.vm.Coroutine parent;
    descriptor: Lse/krka/kahlua/vm/Coroutine;
  public se.krka.kahlua.vm.KahluaTable environment;
    descriptor: Lse/krka/kahlua/vm/KahluaTable;
  public java.lang.String stackTrace;
    descriptor: Ljava/lang/String;
  private final java.util.ArrayList<se.krka.kahlua.vm.UpValue> liveUpvalues;
    descriptor: Ljava/util/ArrayList;
  private static final int MAX_STACK_SIZE;
    descriptor: I
  private static final int INITIAL_STACK_SIZE;
    descriptor: I
  private static final int MAX_CALL_FRAME_STACK_SIZE;
    descriptor: I
  private static final int INITIAL_CALL_FRAME_STACK_SIZE;
    descriptor: I
  public java.lang.Object[] objectStack;
    descriptor: [Ljava/lang/Object;
  private int top;
    descriptor: I
  private se.krka.kahlua.vm.LuaCallFrame[] callFrameStack;
    descriptor: [Lse/krka/kahlua/vm/LuaCallFrame;
  private int callFrameTop;
    descriptor: I
  public se.krka.kahlua.vm.Coroutine();
    descriptor: ()V

  public se.krka.kahlua.vm.Coroutine getParent();
    descriptor: ()Lse/krka/kahlua/vm/Coroutine;

  public se.krka.kahlua.vm.Coroutine(se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable, se.krka.kahlua.vm.KahluaThread);
    descriptor: (Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;Lse/krka/kahlua/vm/KahluaThread;)V

  public se.krka.kahlua.vm.Coroutine(se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)V

  public se.krka.kahlua.vm.LuaCallFrame pushNewCallFrame(se.krka.kahlua.vm.LuaClosure, se.krka.kahlua.vm.JavaFunction, int, int, int, boolean, boolean);
    descriptor: (Lse/krka/kahlua/vm/LuaClosure;Lse/krka/kahlua/vm/JavaFunction;IIIZZ)Lse/krka/kahlua/vm/LuaCallFrame;

  public void popCallFrame();
    descriptor: ()V

  private void ensureCallFrameStackSize(int);
    descriptor: (I)V

  public void setCallFrameStackTop(int);
    descriptor: (I)V

  private void callFrameStackClear(int, int);
    descriptor: (II)V

  private void ensureStacksize(int);
    descriptor: (I)V

  public void setTop(int);
    descriptor: (I)V

  public void stackCopy(int, int, int);
    descriptor: (III)V

  public void stackCopyNoDebugStuff(int, int, int);
    descriptor: (III)V

  public void stackClear(int, int);
    descriptor: (II)V

  public void closeUpvalues(int);
    descriptor: (I)V

  public se.krka.kahlua.vm.UpValue findUpvalue(int);
    descriptor: (I)Lse/krka/kahlua/vm/UpValue;

  public java.lang.Object getObjectFromStack(int);
    descriptor: (I)Ljava/lang/Object;

  public int getObjectStackSize();
    descriptor: ()I

  public se.krka.kahlua.vm.LuaCallFrame getParentCallframe();
    descriptor: ()Lse/krka/kahlua/vm/LuaCallFrame;

  public se.krka.kahlua.vm.LuaCallFrame currentCallFrame();
    descriptor: ()Lse/krka/kahlua/vm/LuaCallFrame;

  public int getTop();
    descriptor: ()I

  public se.krka.kahlua.vm.LuaCallFrame getParent(int);
    descriptor: (I)Lse/krka/kahlua/vm/LuaCallFrame;

  public se.krka.kahlua.vm.LuaCallFrame getParentNoAssert(int);
    descriptor: (I)Lse/krka/kahlua/vm/LuaCallFrame;

  public java.lang.String getCurrentStackTrace(int, int, int);
    descriptor: (III)Ljava/lang/String;

  public void cleanCallFrames(se.krka.kahlua.vm.LuaCallFrame);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;)V

  public void addStackTrace(se.krka.kahlua.vm.LuaCallFrame);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;)V

  private java.lang.String getStackTrace(se.krka.kahlua.vm.LuaCallFrame);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;)Ljava/lang/String;

  public boolean isDead();
    descriptor: ()Z

  public se.krka.kahlua.vm.Platform getPlatform();
    descriptor: ()Lse/krka/kahlua/vm/Platform;

  public java.lang.String getStatus();
    descriptor: ()Ljava/lang/String;

  public boolean atBottom();
    descriptor: ()Z

  public int getCallframeTop();
    descriptor: ()I

  public se.krka.kahlua.vm.LuaCallFrame[] getCallframeStack();
    descriptor: ()[Lse/krka/kahlua/vm/LuaCallFrame;

  public se.krka.kahlua.vm.LuaCallFrame getCallFrame(int);
    descriptor: (I)Lse/krka/kahlua/vm/LuaCallFrame;

  public static void yieldHelper(se.krka.kahlua.vm.LuaCallFrame, se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;Lse/krka/kahlua/vm/LuaCallFrame;I)V

  public void resume(se.krka.kahlua.vm.Coroutine);
    descriptor: (Lse/krka/kahlua/vm/Coroutine;)V

  public se.krka.kahlua.vm.KahluaThread getThread();
    descriptor: ()Lse/krka/kahlua/vm/KahluaThread;

  public void destroy();
    descriptor: ()V
}

===== se.krka.kahlua.vm.JavaFunction =====
Compiled from "JavaFunction.java"
public interface se.krka.kahlua.vm.JavaFunction {
  public abstract int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I
}

===== se.krka.kahlua.vm.KahluaArray$1 =====
Compiled from "KahluaArray.java"
class se.krka.kahlua.vm.KahluaArray$1 implements se.krka.kahlua.vm.KahluaTableIterator {
  private java.lang.Double curKey;
    descriptor: Ljava/lang/Double;
  private java.lang.Object curValue;
    descriptor: Ljava/lang/Object;
  private int index;
    descriptor: I
  final se.krka.kahlua.vm.KahluaArray this$0;
    descriptor: Lse/krka/kahlua/vm/KahluaArray;
  se.krka.kahlua.vm.KahluaArray$1(se.krka.kahlua.vm.KahluaArray);
    descriptor: (Lse/krka/kahlua/vm/KahluaArray;)V

  public int call(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)I

  public boolean advance();
    descriptor: ()Z

  public java.lang.Object getKey();
    descriptor: ()Ljava/lang/Object;

  public java.lang.Object getValue();
    descriptor: ()Ljava/lang/Object;
}

===== se.krka.kahlua.vm.KahluaArray =====
Compiled from "KahluaArray.java"
public class se.krka.kahlua.vm.KahluaArray implements se.krka.kahlua.vm.KahluaTable {
  private se.krka.kahlua.vm.KahluaTable metatable;
    descriptor: Lse/krka/kahlua/vm/KahluaTable;
  private java.lang.Object[] data;
    descriptor: [Ljava/lang/Object;
  private int len;
    descriptor: I
  private boolean recalculateLen;
    descriptor: Z
  public se.krka.kahlua.vm.KahluaArray();
    descriptor: ()V

  public java.lang.String getString(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public int size();
    descriptor: ()I

  public int len();
    descriptor: ()I

  public se.krka.kahlua.vm.KahluaTableIterator iterator();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTableIterator;

  public boolean isEmpty();
    descriptor: ()Z

  public void wipe();
    descriptor: ()V

  public java.lang.Object rawget(int);
    descriptor: (I)Ljava/lang/Object;

  public void rawset(int, java.lang.Object);
    descriptor: (ILjava/lang/Object;)V

  private int getKeyIndex(java.lang.Object);
    descriptor: (Ljava/lang/Object;)I

  public java.lang.Object rawget(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/Object;

  public void rawset(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)V

  public java.lang.Object next(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/Object;

  public se.krka.kahlua.vm.KahluaTable getMetatable();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public void setMetatable(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V

  public java.lang.Class<?> getJavaClass();
    descriptor: ()Ljava/lang/Class;

  public void save(java.nio.ByteBuffer);
    descriptor: (Ljava/nio/ByteBuffer;)V

  public void load(java.nio.ByteBuffer, int);
    descriptor: (Ljava/nio/ByteBuffer;I)V

  public void save(java.io.DataOutputStream) throws java.io.IOException;
    descriptor: (Ljava/io/DataOutputStream;)V

  public void load(java.io.DataInputStream, int) throws java.io.IOException;
    descriptor: (Ljava/io/DataInputStream;I)V
}

===== se.krka.kahlua.vm.KahluaException =====
Compiled from "KahluaException.java"
public class se.krka.kahlua.vm.KahluaException extends java.lang.RuntimeException {
  private static final long serialVersionUID;
    descriptor: J
  public final java.lang.Object errorMessage;
    descriptor: Ljava/lang/Object;
  private final java.lang.String source;
    descriptor: Ljava/lang/String;
  private final int lineNumber;
    descriptor: I
  public se.krka.kahlua.vm.KahluaException(java.lang.Object);
    descriptor: (Ljava/lang/Object;)V

  public se.krka.kahlua.vm.KahluaException(java.lang.Object, java.lang.String, int);
    descriptor: (Ljava/lang/Object;Ljava/lang/String;I)V

  public java.lang.String getMessage();
    descriptor: ()Ljava/lang/String;

  public java.lang.StackTraceElement[] getStackTrace();
    descriptor: ()[Ljava/lang/StackTraceElement;
}

===== se.krka.kahlua.vm.KahluaTable =====
Compiled from "KahluaTable.java"
public interface se.krka.kahlua.vm.KahluaTable {
  public abstract void setMetatable(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V

  public abstract se.krka.kahlua.vm.KahluaTable getMetatable();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public abstract void rawset(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)V

  public abstract java.lang.Object rawget(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/Object;

  public abstract void rawset(int, java.lang.Object);
    descriptor: (ILjava/lang/Object;)V

  public abstract java.lang.Object rawget(int);
    descriptor: (I)Ljava/lang/Object;

  public abstract int len();
    descriptor: ()I

  public abstract se.krka.kahlua.vm.KahluaTableIterator iterator();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTableIterator;

  public abstract boolean isEmpty();
    descriptor: ()Z

  public abstract void wipe();
    descriptor: ()V

  public abstract int size();
    descriptor: ()I

  public abstract void save(java.nio.ByteBuffer) throws java.io.IOException;
    descriptor: (Ljava/nio/ByteBuffer;)V

  public abstract void load(java.nio.ByteBuffer, int) throws java.io.IOException;
    descriptor: (Ljava/nio/ByteBuffer;I)V

  public abstract void save(java.io.DataOutputStream) throws java.io.IOException;
    descriptor: (Ljava/io/DataOutputStream;)V

  public abstract void load(java.io.DataInputStream, int) throws java.io.IOException;
    descriptor: (Ljava/io/DataInputStream;I)V

  public abstract java.lang.String getString(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;
}

===== se.krka.kahlua.vm.KahluaTableIterator =====
Compiled from "KahluaTableIterator.java"
public interface se.krka.kahlua.vm.KahluaTableIterator extends se.krka.kahlua.vm.JavaFunction {
  public abstract boolean advance();
    descriptor: ()Z

  public abstract java.lang.Object getKey();
    descriptor: ()Ljava/lang/Object;

  public abstract java.lang.Object getValue();
    descriptor: ()Ljava/lang/Object;
}

===== se.krka.kahlua.vm.KahluaThread$Entry =====
Compiled from "KahluaThread.java"
public class se.krka.kahlua.vm.KahluaThread$Entry {
  public java.lang.String file;
    descriptor: Ljava/lang/String;
  public double time;
    descriptor: D
  public se.krka.kahlua.vm.KahluaThread$Entry();
    descriptor: ()V
}

===== se.krka.kahlua.vm.KahluaThread$ProfileEntryComparitor =====
Compiled from "KahluaThread.java"
class se.krka.kahlua.vm.KahluaThread$ProfileEntryComparitor implements java.util.Comparator<se.krka.kahlua.vm.KahluaThread$Entry> {
  public se.krka.kahlua.vm.KahluaThread$ProfileEntryComparitor();
    descriptor: ()V

  public int compare(se.krka.kahlua.vm.KahluaThread$Entry, se.krka.kahlua.vm.KahluaThread$Entry);
    descriptor: (Lse/krka/kahlua/vm/KahluaThread$Entry;Lse/krka/kahlua/vm/KahluaThread$Entry;)I

  public int compare(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)I
}

===== se.krka.kahlua.vm.KahluaThread =====
Compiled from "KahluaThread.java"
public class se.krka.kahlua.vm.KahluaThread {
  private static final int FIELDS_PER_FLUSH;
    descriptor: I
  private static final int OP_MOVE;
    descriptor: I
  private static final int OP_LOADK;
    descriptor: I
  private static final int OP_LOADBOOL;
    descriptor: I
  private static final int OP_LOADNIL;
    descriptor: I
  private static final int OP_GETUPVAL;
    descriptor: I
  private static final int OP_GETGLOBAL;
    descriptor: I
  private static final int OP_GETTABLE;
    descriptor: I
  private static final int OP_SETGLOBAL;
    descriptor: I
  private static final int OP_SETUPVAL;
    descriptor: I
  private static final int OP_SETTABLE;
    descriptor: I
  private static final int OP_NEWTABLE;
    descriptor: I
  private static final int OP_SELF;
    descriptor: I
  private static final int OP_ADD;
    descriptor: I
  private static final int OP_SUB;
    descriptor: I
  private static final int OP_MUL;
    descriptor: I
  private static final int OP_DIV;
    descriptor: I
  private static final int OP_MOD;
    descriptor: I
  private static final int OP_POW;
    descriptor: I
  private static final int OP_UNM;
    descriptor: I
  private static final int OP_NOT;
    descriptor: I
  private static final int OP_LEN;
    descriptor: I
  private static final int OP_CONCAT;
    descriptor: I
  private static final int OP_JMP;
    descriptor: I
  private static final int OP_EQ;
    descriptor: I
  private static final int OP_LT;
    descriptor: I
  private static final int OP_LE;
    descriptor: I
  private static final int OP_TEST;
    descriptor: I
  private static final int OP_TESTSET;
    descriptor: I
  private static final int OP_CALL;
    descriptor: I
  private static final int OP_TAILCALL;
    descriptor: I
  private static final int OP_RETURN;
    descriptor: I
  private static final int OP_FORLOOP;
    descriptor: I
  private static final int OP_FORPREP;
    descriptor: I
  private static final int OP_TFORLOOP;
    descriptor: I
  private static final int OP_SETLIST;
    descriptor: I
  private static final int OP_CLOSE;
    descriptor: I
  private static final int OP_CLOSURE;
    descriptor: I
  private static final int OP_VARARG;
    descriptor: I
  private static final int MAX_INDEX_RECURSION;
    descriptor: I
  private static final java.lang.String[] meta_ops;
    descriptor: [Ljava/lang/String;
  public static se.krka.kahlua.vm.LuaCallFrame lastCallFrame;
    descriptor: Lse/krka/kahlua/vm/LuaCallFrame;
  private final se.krka.kahlua.vm.Coroutine rootCoroutine;
    descriptor: Lse/krka/kahlua/vm/Coroutine;
  private final java.util.Map<java.lang.Class<?>, se.krka.kahlua.vm.KahluaTable> cachedMetatables;
    descriptor: Ljava/util/Map;
  public se.krka.kahlua.vm.Coroutine currentCoroutine;
    descriptor: Lse/krka/kahlua/vm/Coroutine;
  private final boolean doProfiling;
    descriptor: Z
  public java.lang.Thread debugOwnerThread;
    descriptor: Ljava/lang/Thread;
  private final java.io.PrintStream out;
    descriptor: Ljava/io/PrintStream;
  private final se.krka.kahlua.vm.Platform platform;
    descriptor: Lse/krka/kahlua/vm/Platform;
  private final java.lang.StringBuilder concatBuffer;
    descriptor: Ljava/lang/StringBuilder;
  public boolean step;
    descriptor: Z
  public java.lang.String currentfile;
    descriptor: Ljava/lang/String;
  public int currentLine;
    descriptor: I
  public int lastLine;
    descriptor: I
  public int lastCallFrameIdx;
    descriptor: I
  public boolean reset;
    descriptor: Z
  public java.util.ArrayList<se.krka.kahlua.vm.KahluaThread$Entry> profileEntries;
    descriptor: Ljava/util/ArrayList;
  public java.util.HashMap<java.lang.String, se.krka.kahlua.vm.KahluaThread$Entry> profileEntryMap;
    descriptor: Ljava/util/HashMap;
  private static final java.lang.String CLASS_NAME;
    descriptor: Ljava/lang/String;
  private static final java.lang.String METHOD_NAME_LUA_MAINLOOP;
    descriptor: Ljava/lang/String;
  public static int errorCount;
    descriptor: I
  public static final java.util.ArrayList<java.lang.String> m_errors_list;
    descriptor: Ljava/util/ArrayList;
  private final java.lang.StringBuilder stringBuilder;
    descriptor: Ljava/lang/StringBuilder;
  private final java.io.StringWriter stringWriter;
    descriptor: Ljava/io/StringWriter;
  private final java.io.PrintWriter printWriter;
    descriptor: Ljava/io/PrintWriter;
  java.util.HashMap<java.lang.String, java.util.ArrayList<java.lang.Long>> breakpointMap;
    descriptor: Ljava/util/HashMap;
  java.util.HashMap<se.krka.kahlua.vm.KahluaTable, java.util.ArrayList<java.lang.Object>> breakpointDataMap;
    descriptor: Ljava/util/HashMap;
  java.util.HashMap<se.krka.kahlua.vm.KahluaTable, java.util.ArrayList<java.lang.Object>> breakpointReadDataMap;
    descriptor: Ljava/util/HashMap;
  public boolean stepInto;
    descriptor: Z
  public se.krka.kahlua.vm.Coroutine getCurrentCoroutine();
    descriptor: ()Lse/krka/kahlua/vm/Coroutine;

  public se.krka.kahlua.vm.KahluaThread(se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)V

  public se.krka.kahlua.vm.KahluaThread(java.io.PrintStream, se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/io/PrintStream;Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)V

  public int call(int);
    descriptor: (I)I

  private int callJava(se.krka.kahlua.vm.JavaFunction, int, int, int);
    descriptor: (Lse/krka/kahlua/vm/JavaFunction;III)I

  private final java.lang.Object prepareMetatableCall(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/Object;

  public boolean isCurrent(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)Z

  public static boolean isLuaMainloop(java.lang.StackTraceElement);
    descriptor: (Ljava/lang/StackTraceElement;)Z

  private final void luaMainloop();
    descriptor: ()V

  private void DoProfileTiming(java.lang.String, long, long);
    descriptor: (Ljava/lang/String;JJ)V

  public java.lang.StringBuilder startErrorMessage();
    descriptor: ()Ljava/lang/StringBuilder;

  public void flushErrorMessage();
    descriptor: ()V

  public void doStacktraceProper(se.krka.kahlua.vm.LuaCallFrame);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;)V

  public void doStacktraceProper();
    descriptor: ()V

  public void debugException(java.lang.Throwable);
    descriptor: (Ljava/lang/Throwable;)V

  protected java.lang.Object getMetaOp(java.lang.Object, java.lang.String);
    descriptor: (Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/Object;

  private final java.lang.Object getCompMetaOp(java.lang.Object, java.lang.Object, java.lang.String);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/Object;

  private final java.lang.Object getBinMetaOp(java.lang.Object, java.lang.Object, java.lang.String);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/Object;

  private final java.lang.Object getRegisterOrConstant(se.krka.kahlua.vm.LuaCallFrame, int, se.krka.kahlua.vm.Prototype);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;ILse/krka/kahlua/vm/Prototype;)Ljava/lang/Object;

  private static final int getA8(int);
    descriptor: (I)I

  private static final int getC9(int);
    descriptor: (I)I

  private static final int getB9(int);
    descriptor: (I)I

  private static final int getBx(int);
    descriptor: (I)I

  private static final int getSBx(int);
    descriptor: (I)I

  private java.lang.Double primitiveMath(java.lang.Double, java.lang.Double, int);
    descriptor: (Ljava/lang/Double;Ljava/lang/Double;I)Ljava/lang/Double;

  public java.lang.Object call(java.lang.Object, java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;

  public java.lang.Object call(java.lang.Object, java.lang.Object[]);
    descriptor: (Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;

  public java.lang.Object tableget(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;

  public void tableSet(java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V

  public void setmetatable(java.lang.Object, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/lang/Object;Lse/krka/kahlua/vm/KahluaTable;)V

  public java.lang.Object getmetatable(java.lang.Object, boolean);
    descriptor: (Ljava/lang/Object;Z)Ljava/lang/Object;

  private se.krka.kahlua.vm.KahluaTable getClassMetatable(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Lse/krka/kahlua/vm/KahluaTable;

  public java.lang.Object[] pcall(java.lang.Object, java.lang.Object[]);
    descriptor: (Ljava/lang/Object;[Ljava/lang/Object;)[Ljava/lang/Object;

  public void pcallvoid(java.lang.Object, java.lang.Object[]);
    descriptor: (Ljava/lang/Object;[Ljava/lang/Object;)V

  public void pcallvoid(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)V

  public void pcallvoid(java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V

  public void pcallvoid(java.lang.Object, java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V

  public java.lang.Boolean pcallBoolean(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Boolean;

  public java.lang.Boolean pcallBoolean(java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Boolean;

  public java.lang.Boolean pcallBoolean(java.lang.Object, java.lang.Object, java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Boolean;

  public java.lang.Boolean pcallBoolean(java.lang.Object, java.lang.Object[]);
    descriptor: (Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Boolean;

  public java.lang.Object[] pcall(java.lang.Object);
    descriptor: (Ljava/lang/Object;)[Ljava/lang/Object;

  public int pcall(int);
    descriptor: (I)I

  public se.krka.kahlua.vm.KahluaTable getEnvironment();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public java.io.PrintStream getOut();
    descriptor: ()Ljava/io/PrintStream;

  public se.krka.kahlua.vm.Platform getPlatform();
    descriptor: ()Lse/krka/kahlua/vm/Platform;

  public void breakpointToggle(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)V

  public boolean hasBreakpoint(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)Z

  public void toggleBreakOnChange(se.krka.kahlua.vm.KahluaTable, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)V

  public void toggleBreakOnRead(se.krka.kahlua.vm.KahluaTable, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)V

  public boolean hasDataBreakpoint(se.krka.kahlua.vm.KahluaTable, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)Z

  public boolean hasReadDataBreakpoint(se.krka.kahlua.vm.KahluaTable, java.lang.Object);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/Object;)Z

  protected void setLocalVarToStack(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)V

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.vm.KahluaUtil =====
Compiled from "KahluaUtil.java"
public class se.krka.kahlua.vm.KahluaUtil {
  private static final java.lang.Object WORKER_THREAD_KEY;
    descriptor: Ljava/lang/Object;
  private static final java.lang.String TYPE_NIL;
    descriptor: Ljava/lang/String;
  private static final java.lang.String TYPE_STRING;
    descriptor: Ljava/lang/String;
  private static final java.lang.String TYPE_NUMBER;
    descriptor: Ljava/lang/String;
  private static final java.lang.String TYPE_BOOLEAN;
    descriptor: Ljava/lang/String;
  private static final java.lang.String TYPE_FUNCTION;
    descriptor: Ljava/lang/String;
  private static final java.lang.String TYPE_TABLE;
    descriptor: Ljava/lang/String;
  private static final java.lang.String TYPE_COROUTINE;
    descriptor: Ljava/lang/String;
  private static final java.lang.String TYPE_USERDATA;
    descriptor: Ljava/lang/String;
  public se.krka.kahlua.vm.KahluaUtil();
    descriptor: ()V

  public static double fromDouble(java.lang.Object);
    descriptor: (Ljava/lang/Object;)D

  public static java.lang.Double toDouble(double);
    descriptor: (D)Ljava/lang/Double;

  public static java.lang.Double toDouble(long);
    descriptor: (J)Ljava/lang/Double;

  public static java.lang.Boolean toBoolean(boolean);
    descriptor: (Z)Ljava/lang/Boolean;

  public static boolean boolEval(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Z

  public static se.krka.kahlua.vm.LuaClosure loadByteCodeFromFile(java.io.File, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/io/File;Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/LuaClosure;

  public static se.krka.kahlua.vm.LuaClosure loadByteCodeFromResource(java.lang.String, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Ljava/lang/String;Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/LuaClosure;

  private static se.krka.kahlua.vm.LuaClosure getLuaClosure(se.krka.kahlua.vm.KahluaTable, java.io.InputStream) throws java.io.IOException;
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Ljava/io/InputStream;)Lse/krka/kahlua/vm/LuaClosure;

  public static void luaAssert(boolean, java.lang.String);
    descriptor: (ZLjava/lang/String;)V

  public static void fail(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public static double round(double);
    descriptor: (D)D

  public static long ipow(long, int);
    descriptor: (JI)J

  public static boolean isNegative(double);
    descriptor: (D)Z

  public static se.krka.kahlua.vm.KahluaTable getClassMetatables(se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaTable;

  public static se.krka.kahlua.vm.KahluaThread getWorkerThread(se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/KahluaThread;

  public static void setWorkerThread(se.krka.kahlua.vm.KahluaTable, se.krka.kahlua.vm.KahluaThread);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Lse/krka/kahlua/vm/KahluaThread;)V

  public static se.krka.kahlua.vm.KahluaTable getOrCreateTable(se.krka.kahlua.vm.Platform, se.krka.kahlua.vm.KahluaTable, java.lang.String);
    descriptor: (Lse/krka/kahlua/vm/Platform;Lse/krka/kahlua/vm/KahluaTable;Ljava/lang/String;)Lse/krka/kahlua/vm/KahluaTable;

  public static void setupLibrary(se.krka.kahlua.vm.KahluaTable, se.krka.kahlua.vm.KahluaThread, java.io.File);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Lse/krka/kahlua/vm/KahluaThread;Ljava/io/File;)V

  public static void setupLibraryText(se.krka.kahlua.vm.KahluaTable, se.krka.kahlua.vm.KahluaThread, java.io.File);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;Lse/krka/kahlua/vm/KahluaThread;Ljava/io/File;)V

  public static java.lang.String numberToString(java.lang.Double);
    descriptor: (Ljava/lang/Double;)Ljava/lang/String;

  public static java.lang.String type(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/String;

  public static boolean isUserdata(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Z

  public static boolean isTable(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Z

  public static boolean isFunction(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Z

  public static java.lang.String tostring(java.lang.Object, se.krka.kahlua.vm.KahluaThread);
    descriptor: (Ljava/lang/Object;Lse/krka/kahlua/vm/KahluaThread;)Ljava/lang/String;

  private static java.lang.String tableToString(java.lang.Object, se.krka.kahlua.vm.KahluaThread);
    descriptor: (Ljava/lang/Object;Lse/krka/kahlua/vm/KahluaThread;)Ljava/lang/String;

  public static java.lang.String identityHashCode(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/String;

  public static java.lang.Double tonumber(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/Double;

  public static java.lang.Double tonumber(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)Ljava/lang/Double;

  public static java.lang.String rawTostring(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/String;

  public static java.lang.String rawTostring2(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/String;

  public static java.lang.StackTraceElement rawToStackTraceElement(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/StackTraceElement;

  public static java.lang.Double rawTonumber(java.lang.Object);
    descriptor: (Ljava/lang/Object;)Ljava/lang/Double;

  public static java.lang.String getStringArg(se.krka.kahlua.vm.LuaCallFrame, int, java.lang.String);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;ILjava/lang/String;)Ljava/lang/String;

  public static java.lang.String getOptionalStringArg(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)Ljava/lang/String;

  public static java.lang.Double getNumberArg(se.krka.kahlua.vm.LuaCallFrame, int, java.lang.String);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;ILjava/lang/String;)Ljava/lang/Double;

  public static java.lang.Double getOptionalNumberArg(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)Ljava/lang/Double;

  private static void fail(int, java.lang.String, java.lang.String, java.lang.String);
    descriptor: (ILjava/lang/String;Ljava/lang/String;Ljava/lang/String;)V

  public static void assertArgNotNull(java.lang.Object, int, java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/Object;ILjava/lang/String;Ljava/lang/String;)V

  public static java.lang.Object getOptionalArg(se.krka.kahlua.vm.LuaCallFrame, int);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;I)Ljava/lang/Object;

  public static java.lang.Object getArg(se.krka.kahlua.vm.LuaCallFrame, int, java.lang.String);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;ILjava/lang/String;)Ljava/lang/Object;

  public static int len(se.krka.kahlua.vm.KahluaTable, int, int);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;II)I

  public static double getDoubleArg(se.krka.kahlua.vm.LuaCallFrame, int, java.lang.String);
    descriptor: (Lse/krka/kahlua/vm/LuaCallFrame;ILjava/lang/String;)D

  static {};
    descriptor: ()V
}

===== se.krka.kahlua.vm.LuaCallFrame =====
Compiled from "LuaCallFrame.java"
public final class se.krka.kahlua.vm.LuaCallFrame {
  private final se.krka.kahlua.vm.Platform platform;
    descriptor: Lse/krka/kahlua/vm/Platform;
  public final se.krka.kahlua.vm.Coroutine coroutine;
    descriptor: Lse/krka/kahlua/vm/Coroutine;
  public se.krka.kahlua.vm.LuaClosure closure;
    descriptor: Lse/krka/kahlua/vm/LuaClosure;
  public se.krka.kahlua.vm.JavaFunction javaFunction;
    descriptor: Lse/krka/kahlua/vm/JavaFunction;
  public int pc;
    descriptor: I
  public int localBase;
    descriptor: I
  int returnBase;
    descriptor: I
  public int nArguments;
    descriptor: I
  boolean fromLua;
    descriptor: Z
  public boolean canYield;
    descriptor: Z
  boolean restoreTop;
    descriptor: Z
  public int localsAssigned;
    descriptor: I
  public final zombie.core.utils.HashMap localVarToStackMap;
    descriptor: Lzombie/core/utils/HashMap;
  public final zombie.core.utils.HashMap localStackToVarMap;
    descriptor: Lzombie/core/utils/HashMap;
  public final java.util.ArrayList<java.lang.String> localVarNames;
    descriptor: Ljava/util/ArrayList;
  public se.krka.kahlua.vm.LuaCallFrame(se.krka.kahlua.vm.Coroutine);
    descriptor: (Lse/krka/kahlua/vm/Coroutine;)V

  public java.lang.String getFilename();
    descriptor: ()Ljava/lang/String;

  public final void set(int, java.lang.Object);
    descriptor: (ILjava/lang/Object;)V

  public final java.lang.Object get(int);
    descriptor: (I)Ljava/lang/Object;

  public int push(java.lang.Object);
    descriptor: (Ljava/lang/Object;)I

  public int push(java.lang.Object, java.lang.Object);
    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)I

  public int pushNil();
    descriptor: ()I

  public final void stackCopy(int, int, int);
    descriptor: (III)V

  public void stackClear(int, int);
    descriptor: (II)V

  public void clearFromIndex(int);
    descriptor: (I)V

  public final void setTop(int);
    descriptor: (I)V

  public void closeUpvalues(int);
    descriptor: (I)V

  public se.krka.kahlua.vm.UpValue findUpvalue(int);
    descriptor: (I)Lse/krka/kahlua/vm/UpValue;

  public int getTop();
    descriptor: ()I

  public void init();
    descriptor: ()V

  public void setPrototypeStacksize();
    descriptor: ()V

  public void pushVarargs(int, int);
    descriptor: (II)V

  public se.krka.kahlua.vm.KahluaTable getEnvironment();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public boolean isJava();
    descriptor: ()Z

  public boolean isLua();
    descriptor: ()Z

  public java.lang.String toString2();
    descriptor: ()Ljava/lang/String;

  public java.lang.StackTraceElement toStackTraceElement();
    descriptor: ()Ljava/lang/StackTraceElement;

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;

  public se.krka.kahlua.vm.Platform getPlatform();
    descriptor: ()Lse/krka/kahlua/vm/Platform;

  void setup(se.krka.kahlua.vm.LuaClosure, se.krka.kahlua.vm.JavaFunction, int, int, int, boolean, boolean);
    descriptor: (Lse/krka/kahlua/vm/LuaClosure;Lse/krka/kahlua/vm/JavaFunction;IIIZZ)V

  public se.krka.kahlua.vm.KahluaThread getThread();
    descriptor: ()Lse/krka/kahlua/vm/KahluaThread;

  public se.krka.kahlua.vm.LuaClosure getClosure();
    descriptor: ()Lse/krka/kahlua/vm/LuaClosure;

  public void setLocalVarToStack(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)V

  public java.lang.String getNameOfStack(int);
    descriptor: (I)Ljava/lang/String;

  public void printoutLocalVars();
    descriptor: ()V

  public int getLocalVarCount();
    descriptor: ()I

  public java.lang.String getLocalVarName(int);
    descriptor: (I)Ljava/lang/String;

  public int getLocalVarStackIndex(int);
    descriptor: (I)I
}

===== se.krka.kahlua.vm.LuaClosure$DebugInfo =====
Compiled from "LuaClosure.java"
class se.krka.kahlua.vm.LuaClosure$DebugInfo {
  private java.lang.String rawFileName;
    descriptor: Ljava/lang/String;
  private java.lang.String rawPrototypeName;
    descriptor: Ljava/lang/String;
  private int rawLineCount;
    descriptor: I
  private java.lang.String fileName;
    descriptor: Ljava/lang/String;
  private java.lang.String functionName;
    descriptor: Ljava/lang/String;
  private java.lang.String sourceName;
    descriptor: Ljava/lang/String;
  private java.lang.String modName;
    descriptor: Ljava/lang/String;
  final se.krka.kahlua.vm.LuaClosure this$0;
    descriptor: Lse/krka/kahlua/vm/LuaClosure;
  private se.krka.kahlua.vm.LuaClosure$DebugInfo(se.krka.kahlua.vm.LuaClosure);
    descriptor: (Lse/krka/kahlua/vm/LuaClosure;)V

  private boolean isDirty();
    descriptor: ()Z

  private void updateDirty();
    descriptor: ()V

  public java.lang.String getSourceName();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getModName();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getFunctionName();
    descriptor: ()Ljava/lang/String;

  private java.lang.String generateFileName();
    descriptor: ()Ljava/lang/String;

  private java.lang.String generateFunctionName();
    descriptor: ()Ljava/lang/String;

  private java.lang.String generateModName();
    descriptor: ()Ljava/lang/String;

  private java.lang.String getRawFileName();
    descriptor: ()Ljava/lang/String;

  private java.lang.String getRawPrototypeName();
    descriptor: ()Ljava/lang/String;
}

===== se.krka.kahlua.vm.LuaClosure =====
Compiled from "LuaClosure.java"
public final class se.krka.kahlua.vm.LuaClosure {
  public final se.krka.kahlua.vm.Prototype prototype;
    descriptor: Lse/krka/kahlua/vm/Prototype;
  public se.krka.kahlua.vm.KahluaTable env;
    descriptor: Lse/krka/kahlua/vm/KahluaTable;
  public final se.krka.kahlua.vm.UpValue[] upvalues;
    descriptor: [Lse/krka/kahlua/vm/UpValue;
  public java.lang.String debugName;
    descriptor: Ljava/lang/String;
  private se.krka.kahlua.vm.LuaClosure$DebugInfo debugInfo;
    descriptor: Lse/krka/kahlua/vm/LuaClosure$DebugInfo;
  public se.krka.kahlua.vm.LuaClosure(se.krka.kahlua.vm.Prototype, se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/Prototype;Lse/krka/kahlua/vm/KahluaTable;)V

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;

  public java.lang.String toString2(int);
    descriptor: (I)Ljava/lang/String;

  public java.lang.StackTraceElement toStackTraceElement(int);
    descriptor: (I)Ljava/lang/StackTraceElement;

  private boolean isBuiltInFunction();
    descriptor: ()Z

  private se.krka.kahlua.vm.LuaClosure$DebugInfo getDebugInfo();
    descriptor: ()Lse/krka/kahlua/vm/LuaClosure$DebugInfo;
}

===== se.krka.kahlua.vm.Platform =====
Compiled from "Platform.java"
public interface se.krka.kahlua.vm.Platform {
  public abstract double pow(double, double);
    descriptor: (DD)D

  public abstract se.krka.kahlua.vm.KahluaTable newTable();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public abstract se.krka.kahlua.vm.KahluaTable newEnvironment();
    descriptor: ()Lse/krka/kahlua/vm/KahluaTable;

  public abstract void setupEnvironment(se.krka.kahlua.vm.KahluaTable);
    descriptor: (Lse/krka/kahlua/vm/KahluaTable;)V
}

===== se.krka.kahlua.vm.Prototype =====
Compiled from "Prototype.java"
public final class se.krka.kahlua.vm.Prototype {
  public int[] code;
    descriptor: [I
  public java.lang.Object[] constants;
    descriptor: [Ljava/lang/Object;
  public se.krka.kahlua.vm.Prototype[] prototypes;
    descriptor: [Lse/krka/kahlua/vm/Prototype;
  public int numParams;
    descriptor: I
  public boolean isVararg;
    descriptor: Z
  public java.lang.String name;
    descriptor: Ljava/lang/String;
  public int[] lines;
    descriptor: [I
  public int numUpvalues;
    descriptor: I
  public int maxStacksize;
    descriptor: I
  public java.lang.String file;
    descriptor: Ljava/lang/String;
  public java.lang.String filename;
    descriptor: Ljava/lang/String;
  public java.lang.String[] locvars;
    descriptor: [Ljava/lang/String;
  public int[] locvarlines;
    descriptor: [I
  public se.krka.kahlua.vm.Prototype();
    descriptor: ()V

  public se.krka.kahlua.vm.Prototype(java.io.DataInputStream, boolean, java.lang.String, int) throws java.io.IOException;
    descriptor: (Ljava/io/DataInputStream;ZLjava/lang/String;I)V

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;

  private static java.lang.String readLuaString(java.io.DataInputStream, int, boolean) throws java.io.IOException;
    descriptor: (Ljava/io/DataInputStream;IZ)Ljava/lang/String;

  public static int rev(int);
    descriptor: (I)I

  public static long rev(long);
    descriptor: (J)J

  public static int toInt(int, boolean);
    descriptor: (IZ)I

  public static long toLong(long, boolean);
    descriptor: (JZ)J

  public static se.krka.kahlua.vm.LuaClosure loadByteCode(java.io.DataInputStream, se.krka.kahlua.vm.KahluaTable) throws java.io.IOException;
    descriptor: (Ljava/io/DataInputStream;Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/LuaClosure;

  private static void loadAssert(boolean, java.lang.String) throws java.io.IOException;
    descriptor: (ZLjava/lang/String;)V

  public static se.krka.kahlua.vm.LuaClosure loadByteCode(java.io.InputStream, se.krka.kahlua.vm.KahluaTable) throws java.io.IOException;
    descriptor: (Ljava/io/InputStream;Lse/krka/kahlua/vm/KahluaTable;)Lse/krka/kahlua/vm/LuaClosure;

  public void dump(java.io.OutputStream) throws java.io.IOException;
    descriptor: (Ljava/io/OutputStream;)V

  private void dumpPrototype(java.io.DataOutputStream) throws java.io.IOException;
    descriptor: (Ljava/io/DataOutputStream;)V

  private static void dumpString(java.lang.String, java.io.DataOutputStream) throws java.io.IOException;
    descriptor: (Ljava/lang/String;Ljava/io/DataOutputStream;)V
}

===== se.krka.kahlua.vm.UpValue =====
Compiled from "UpValue.java"
public final class se.krka.kahlua.vm.UpValue {
  private se.krka.kahlua.vm.Coroutine coroutine;
    descriptor: Lse/krka/kahlua/vm/Coroutine;
  private final int index;
    descriptor: I
  private java.lang.Object value;
    descriptor: Ljava/lang/Object;
  public se.krka.kahlua.vm.UpValue(se.krka.kahlua.vm.Coroutine, int);
    descriptor: (Lse/krka/kahlua/vm/Coroutine;I)V

  public int getIndex();
    descriptor: ()I

  public final java.lang.Object getValue();
    descriptor: ()Ljava/lang/Object;

  public final void setValue(java.lang.Object);
    descriptor: (Ljava/lang/Object;)V

  public void close();
    descriptor: ()V
}


```

## Appendix D — Exposer exposed classes

```text
zombie/ai/MapKnowledge
zombie/ai/sadisticAIDirector/SleepingEvent
zombie/ai/states/AttackState
zombie/ai/states/BurntToDeath
zombie/ai/states/ClimbDownSheetRopeState
zombie/ai/states/ClimbOverFenceState
zombie/ai/states/ClimbOverWallState
zombie/ai/states/ClimbSheetRopeState
zombie/ai/states/ClimbThroughWindowState
zombie/ai/states/CloseWindowState
zombie/ai/states/CrawlingZombieTurnState
zombie/ai/states/FakeDeadAttackState
zombie/ai/states/FakeDeadZombieState
zombie/ai/states/FishingState
zombie/ai/states/FitnessState
zombie/ai/states/IdleState
zombie/ai/states/LungeState
zombie/ai/states/OpenWindowState
zombie/ai/states/PathFindState
zombie/ai/states/PlayerActionsState
zombie/ai/states/PlayerAimState
zombie/ai/states/PlayerEmoteState
zombie/ai/states/PlayerExtState
zombie/ai/states/PlayerFallDownState
zombie/ai/states/PlayerFallingState
zombie/ai/states/PlayerGetUpState
zombie/ai/states/PlayerHitReactionPVPState
zombie/ai/states/PlayerHitReactionState
zombie/ai/states/PlayerKnockedDown
zombie/ai/states/PlayerOnGroundState
zombie/ai/states/player/PlayerMilkAnimalState
zombie/ai/states/player/PlayerMovementState
zombie/ai/states/player/PlayerPetAnimalState
zombie/ai/states/player/PlayerShearAnimalState
zombie/ai/states/PlayerSitOnFurnitureState
zombie/ai/states/PlayerSitOnGroundState
zombie/ai/states/PlayerStrafeState
zombie/ai/states/SmashWindowState
zombie/ai/states/StaggerBackState
zombie/ai/states/SwipeStatePlayer
zombie/ai/states/ThumpState
zombie/ai/states/WalkTowardState
zombie/ai/states/ZombieFallDownState
zombie/ai/states/ZombieGetDownState
zombie/ai/states/ZombieGetUpState
zombie/ai/states/ZombieIdleState
zombie/ai/states/ZombieOnGroundState
zombie/ai/states/ZombieReanimateState
zombie/ai/states/ZombieSittingState
zombie/AmbientStreamManager
zombie/audio/BaseSoundEmitter
zombie/audio/DummySoundBank
zombie/audio/DummySoundEmitter
zombie/audio/GameSound
zombie/audio/GameSoundClip
zombie/audio/MusicIntensityConfig
zombie/audio/MusicIntensityEvent
zombie/audio/MusicIntensityEvents
zombie/audio/MusicThreatConfig
zombie/audio/MusicThreatStatus
zombie/audio/MusicThreatStatuses
zombie/BaseAmbientStreamManager
zombie/basements/Basements
zombie/basements/BasementsV1
zombie/buildingRooms/BuildingRoomsEditor
zombie/characters/animals/AnimalAllele
zombie/characters/animals/AnimalChunk
zombie/characters/animals/AnimalDefinitions
zombie/characters/animals/AnimalGene
zombie/characters/animals/AnimalGenomeDefinitions
zombie/characters/animals/AnimalPartsDefinitions
zombie/characters/animals/AnimalTracks
zombie/characters/animals/behavior/BaseAnimalBehavior
zombie/characters/animals/datas/AnimalBreed
zombie/characters/animals/datas/AnimalData
zombie/characters/animals/IsoAnimal
zombie/characters/animals/VirtualAnimal
zombie/characters/AttachedItems/AttachedItem
zombie/characters/AttachedItems/AttachedItems
zombie/characters/AttachedItems/AttachedLocation
zombie/characters/AttachedItems/AttachedLocationGroup
zombie/characters/AttachedItems/AttachedLocations
zombie/characters/BodyDamage/BodyDamage
zombie/characters/BodyDamage/BodyPart
zombie/characters/BodyDamage/BodyPartType
zombie/characters/BodyDamage/Fitness
zombie/characters/BodyDamage/Metabolics
zombie/characters/BodyDamage/Nutrition
zombie/characters/BodyDamage/Thermoregulator
zombie/characters/BodyDamage/Thermoregulator$ThermalNode
zombie/characters/Capability
zombie/characters/CharacterActionAnims
zombie/characters/CharacterInputBindingSet
zombie/characters/CharacterInputBindingSetEntry
zombie/characters/CharacterJoypadAxis2dBinding
zombie/characters/CharacterJoypadButtonBinding
zombie/characters/CharacterSoundEmitter
zombie/characters/CharacterStat
zombie/characters/CharacterTimedActions/LuaTimedAction
zombie/characters/CharacterTimedActions/LuaTimedActionNew
zombie/characters/CheatType
zombie/characters/DummyCharacterSoundEmitter
zombie/characters/Faction
zombie/characters/HaloTextHelper
zombie/characters/HaloTextHelper$ColorRGB
zombie/characters/IsoDummyCameraCharacter
zombie/characters/IsoGameCharacter
zombie/characters/IsoGameCharacter$Location
zombie/characters/IsoGameCharacter$PerkInfo
zombie/characters/IsoGameCharacter$XP
zombie/characters/IsoPlayer
zombie/characters/IsoSurvivor
zombie/characters/IsoZombie
zombie/characters/Moodles/Moodle
zombie/characters/Moodles/Moodles
zombie/characters/MoveDeltaModifiers
zombie/characters/NetworkUser
zombie/characters/PlayerCraftHistory
zombie/characters/Position3D
zombie/characters/professions/CharacterProfessionDefinition
zombie/characters/Role
zombie/characters/Safety
zombie/characters/skills/PerkFactory
zombie/characters/skills/PerkFactory$Perk
zombie/characters/skills/PerkFactory$Perks
zombie/characters/Stats
zombie/characters/SurvivorDesc
zombie/characters/SurvivorFactory
zombie/characters/SurvivorFactory$SurvivorType
zombie/characters/traits/CharacterTraitDefinition
zombie/characters/traits/CharacterTraits
zombie/characters/traits/ObservationFactory
zombie/characters/traits/ObservationFactory$Observation
zombie/characters/WornItems/BodyLocation
zombie/characters/WornItems/BodyLocationGroup
zombie/characters/WornItems/BodyLocations
zombie/characters/WornItems/WornItem
zombie/characters/WornItems/WornItems
zombie/characterTextures/BloodBodyPartType
zombie/characterTextures/BloodClothingType
zombie/chat/ChatBase
zombie/chat/ChatMessage
zombie/chat/ServerChatMessage
zombie/combat/CombatConfig
zombie/combat/CombatConfigCategory
zombie/combat/CombatConfigKey
zombie/config/BooleanConfigOption
zombie/config/ConfigOption
zombie/config/DoubleConfigOption
zombie/config/EnumConfigOption
zombie/config/IntegerConfigOption
zombie/config/StringConfigOption
zombie/core/Clipboard
zombie/core/Color
zombie/core/Colors
zombie/core/Colors$ColNfo
zombie/core/Colors$ColorSet
zombie/core/Core
zombie/core/CreditsName
zombie/core/CreditsRole
zombie/core/CreditsRoleGroup
zombie/core/fonts/AngelCodeFont
zombie/core/GameMode
zombie/core/GameVersion
zombie/core/ImmutableColor
zombie/core/Language
zombie/core/logger/ZLogger
zombie/core/math/PZMath
zombie/core/NetTimedAction
zombie/core/PerformanceSettings
zombie/core/physics/Transform
zombie/core/properties/IsoObjectChange
zombie/core/properties/IsoPropertyType
zombie/core/properties/PropertyContainer
zombie/core/skinnedmodel/advancedanimation/debug/AnimatorDebugMonitor
zombie/core/skinnedmodel/population/BeardStyle
zombie/core/skinnedmodel/population/BeardStyles
zombie/core/skinnedmodel/population/ClothingItem
zombie/core/skinnedmodel/population/HairStyle
zombie/core/skinnedmodel/population/HairStyles
zombie/core/skinnedmodel/population/VoiceStyle
zombie/core/skinnedmodel/population/VoiceStyles
zombie/core/skinnedmodel/runtime/RuntimeAnimationScript
zombie/core/skinnedmodel/visual/AnimalVisual
zombie/core/skinnedmodel/visual/HumanVisual
zombie/core/skinnedmodel/visual/ItemVisual
zombie/core/skinnedmodel/visual/ItemVisuals
zombie/core/SpriteRenderer
zombie/core/stash/Stash
zombie/core/stash/StashBuilding
zombie/core/stash/StashSystem
zombie/core/SurvivalGuideEntry
zombie/core/textures/ColorInfo
zombie/core/textures/NinePatchTexture
zombie/core/textures/Texture
zombie/core/textures/VideoTexture
zombie/core/TradingState
zombie/core/Translator
zombie/core/znet/SteamFriend
zombie/core/znet/SteamUGCDetails
zombie/core/znet/SteamWorkshopItem
zombie/debug/BooleanDebugOption
zombie/debug/DebugCSVExport
zombie/debug/DebugCSVExportFirearms
zombie/debug/DebugCSVExportFluidContainers
zombie/debug/DebugCSVExportMoveableTiles
zombie/debug/DebugLog
zombie/debug/DebugOptions
zombie/debug/DebugType
zombie/debug/LogSeverity
zombie/debug/objects/ObjectDebuggerLua
zombie/DummySoundManager
zombie/entity/Component
zombie/entity/components/attributes/Attribute
zombie/entity/components/attributes/AttributeContainer
zombie/entity/components/attributes/AttributeInstance
zombie/entity/components/attributes/AttributeInstance$Bool
zombie/entity/components/attributes/AttributeInstance$Byte
zombie/entity/components/attributes/AttributeInstance$Double
zombie/entity/components/attributes/AttributeInstance$Enum
zombie/entity/components/attributes/AttributeInstance$EnumSet
zombie/entity/components/attributes/AttributeInstance$EnumStringSet
zombie/entity/components/attributes/AttributeInstance$Float
zombie/entity/components/attributes/AttributeInstance$Int
zombie/entity/components/attributes/AttributeInstance$Long
zombie/entity/components/attributes/AttributeInstance$Numeric
zombie/entity/components/attributes/AttributeInstance$Short
zombie/entity/components/attributes/AttributeInstance$String
zombie/entity/components/attributes/AttributeType
zombie/entity/components/attributes/AttributeType$Bool
zombie/entity/components/attributes/AttributeType$Byte
zombie/entity/components/attributes/AttributeType$Double
zombie/entity/components/attributes/AttributeType$Enum
zombie/entity/components/attributes/AttributeType$EnumSet
zombie/entity/components/attributes/AttributeType$EnumStringSet
zombie/entity/components/attributes/AttributeType$Float
zombie/entity/components/attributes/AttributeType$Int
zombie/entity/components/attributes/AttributeType$Long
zombie/entity/components/attributes/AttributeType$Numeric
zombie/entity/components/attributes/AttributeType$Short
zombie/entity/components/attributes/AttributeType$String
zombie/entity/components/attributes/AttributeUtil
zombie/entity/components/attributes/AttributeValueType
zombie/entity/components/attributes/EnumStringObj
zombie/entity/components/build/BuildLogic
zombie/entity/components/contextmenuconfig/ContextMenuConfig
zombie/entity/components/crafting/BaseCraftingLogic
zombie/entity/components/crafting/BaseCraftingLogic$CachedRecipeInfo
zombie/entity/components/crafting/CraftBench
zombie/entity/components/crafting/CraftLogic
zombie/entity/components/crafting/CraftLogicUILogic
zombie/entity/components/crafting/CraftMode
zombie/entity/components/crafting/CraftRecipeComponent
zombie/entity/components/crafting/CraftRecipeMonitor
zombie/entity/components/crafting/CraftUtil
zombie/entity/components/crafting/DryingCraftLogic
zombie/entity/components/crafting/FluidMatchMode
zombie/entity/components/crafting/FurnaceLogic
zombie/entity/components/crafting/InputFlag
zombie/entity/components/crafting/ItemApplyMode
zombie/entity/components/crafting/MashingLogic
zombie/entity/components/crafting/OutputFlag
zombie/entity/components/crafting/recipe/CraftRecipeData
zombie/entity/components/crafting/recipe/CraftRecipeData$CacheData
zombie/entity/components/crafting/recipe/CraftRecipeData$InputScriptData
zombie/entity/components/crafting/recipe/CraftRecipeData$OutputScriptData
zombie/entity/components/crafting/recipe/CraftRecipeListNode
zombie/entity/components/crafting/recipe/CraftRecipeListNode$CraftRecipeListNodeExpandedState
zombie/entity/components/crafting/recipe/CraftRecipeListNode$CraftRecipeListNodeType
zombie/entity/components/crafting/recipe/CraftRecipeListNodeCollection
zombie/entity/components/crafting/recipe/CraftRecipeManager
zombie/entity/components/crafting/recipe/CraftRecipeSort
zombie/entity/components/crafting/recipe/HandcraftLogic
zombie/entity/components/crafting/recipe/HandcraftLogic$CachedRecipeInfo
zombie/entity/components/crafting/recipe/InputItemNode
zombie/entity/components/crafting/recipe/ItemDataList
zombie/entity/components/crafting/recipe/OutputMapper
zombie/entity/components/crafting/StartMode
zombie/entity/components/fluids/Fluid
zombie/entity/components/fluids/FluidCategory
zombie/entity/components/fluids/FluidConsume
zombie/entity/components/fluids/FluidContainer
zombie/entity/components/fluids/FluidFilter
zombie/entity/components/fluids/FluidFilter$FilterType
zombie/entity/components/fluids/FluidProperties
zombie/entity/components/fluids/FluidSample
zombie/entity/components/fluids/FluidType
zombie/entity/components/fluids/FluidUtil
zombie/entity/components/fluids/PoisonEffect
zombie/entity/components/fluids/PoisonInfo
zombie/entity/components/fluids/SealedFluidProperties
zombie/entity/components/lua/LuaComponent
zombie/entity/components/parts/Parts
zombie/entity/components/resources/Resource
zombie/entity/components/resources/ResourceBlueprint
zombie/entity/components/resources/ResourceChannel
zombie/entity/components/resources/ResourceEnergy
zombie/entity/components/resources/ResourceFlag
zombie/entity/components/resources/ResourceFluid
zombie/entity/components/resources/ResourceIO
zombie/entity/components/resources/ResourceItem
zombie/entity/components/resources/Resources
zombie/entity/components/resources/ResourceType
zombie/entity/components/script/EntityScriptInfo
zombie/entity/components/signals/Signals
zombie/entity/components/sounds/CraftBenchSounds
zombie/entity/components/spriteconfig/SpriteConfig
zombie/entity/components/spriteconfig/SpriteConfigManager
zombie/entity/components/spriteconfig/SpriteConfigManager$FaceInfo
zombie/entity/components/spriteconfig/SpriteConfigManager$ObjectInfo
zombie/entity/components/spriteconfig/SpriteConfigManager$TileInfo
zombie/entity/components/spriteconfig/SpriteOverlayConfig
zombie/entity/components/test/TestComponent
zombie/entity/components/ui/UiConfig
zombie/entity/ComponentType
zombie/entity/debug/EntityDebugTest
zombie/entity/debug/EntityDebugTestType
zombie/entity/energy/Energy
zombie/entity/energy/EnergyType
zombie/entity/EntityBucket
zombie/entity/events/ComponentEvent
zombie/entity/events/ComponentEventType
zombie/entity/events/EntityEvent
zombie/entity/events/EntityEventType
zombie/entity/Family
zombie/entity/GameEntity
zombie/entity/GameEntityFactory
zombie/entity/GameEntityType
zombie/entity/MetaEntity
zombie/entity/meta/MetaTagComponent
zombie/entity/util/Array
zombie/entity/util/assoc/AssocArray
zombie/entity/util/assoc/AssocEnumArray
zombie/entity/util/BitSet
zombie/entity/util/GameEntityUtil
zombie/entity/util/ImmutableArray
zombie/erosion/ErosionConfig
zombie/erosion/ErosionConfig$Debug
zombie/erosion/ErosionConfig$Season
zombie/erosion/ErosionConfig$Seeds
zombie/erosion/ErosionConfig$Time
zombie/erosion/ErosionMain
zombie/erosion/season/ErosionSeason
zombie/GameSounds
zombie/gameStates/AnimationViewerState
zombie/gameStates/AnimationViewerState$BooleanDebugOption
zombie/gameStates/AttachmentEditorState
zombie/gameStates/ChooseGameInfo
zombie/gameStates/ChooseGameInfo$Mod
zombie/gameStates/DebugChunkState
zombie/gameStates/DebugChunkState$BooleanDebugOption
zombie/gameStates/DebugGlobalObjectState
zombie/gameStates/GameLoadingState
zombie/gameStates/LoadingQueueState
zombie/gameStates/MainScreenState
zombie/gameStates/SeamEditorState
zombie/gameStates/SeamEditorState$BooleanDebugOption
zombie/gameStates/SpriteModelEditorState
zombie/gameStates/SpriteModelEditorState$BooleanDebugOption
zombie/gameStates/TermsOfServiceState
zombie/gameStates/TileGeometryState
zombie/gameStates/TileGeometryState$BooleanDebugOption
zombie/GameTime
zombie/GameWindow
zombie/gizmo/Gizmos
zombie/gizmo/RotateGizmo
zombie/gizmo/TransformMode
zombie/gizmo/TranslateGizmo
zombie/globalObjects/CGlobalObject
zombie/globalObjects/CGlobalObjects
zombie/globalObjects/CGlobalObjectSystem
zombie/globalObjects/SGlobalObject
zombie/globalObjects/SGlobalObjects
zombie/globalObjects/SGlobalObjectSystem
zombie/HiddenFromLua
zombie/input/GameKeyboard
zombie/input/JoypadAxis1d
zombie/input/JoypadAxis2d
zombie/input/JoypadButton
zombie/input/KeybindId
zombie/input/Mouse
zombie/inventory/FixingManager
zombie/inventory/InventoryItem
zombie/inventory/ItemContainer
zombie/inventory/ItemPickerJava
zombie/inventory/ItemPickerJava$KeyNamer
zombie/inventory/ItemSpawner
zombie/inventory/RecipeManager
zombie/inventory/recipemanager/RecipeMonitor
zombie/inventory/types/AlarmClock
zombie/inventory/types/AlarmClockClothing
zombie/inventory/types/AnimalInventoryItem
zombie/inventory/types/Clothing
zombie/inventory/types/Clothing$ClothingPatch
zombie/inventory/types/Clothing$ClothingPatchFabricType
zombie/inventory/types/ComboItem
zombie/inventory/types/Drainable
zombie/inventory/types/DrainableComboItem
zombie/inventory/types/Food
zombie/inventory/types/HandWeapon
zombie/inventory/types/InventoryContainer
zombie/inventory/types/Key
zombie/inventory/types/KeyRing
zombie/inventory/types/Literature
zombie/inventory/types/Moveable
zombie/inventory/types/Radio
zombie/inventory/types/WeaponPart
zombie/inventory/types/WeaponType
zombie/iso/areas/DesignationZone
zombie/iso/areas/DesignationZoneAnimal
zombie/iso/areas/IsoBuilding
zombie/iso/areas/isoregion/data/DataCell
zombie/iso/areas/isoregion/data/DataChunk
zombie/iso/areas/isoregion/IsoRegionLogType
zombie/iso/areas/isoregion/IsoRegions
zombie/iso/areas/isoregion/IsoRegionsLogger
zombie/iso/areas/isoregion/IsoRegionsLogger$IsoRegionLog
zombie/iso/areas/isoregion/IsoRegionsRenderer
zombie/iso/areas/isoregion/IsoRegionsRenderer$BooleanDebugOption
zombie/iso/areas/isoregion/regions/IsoChunkRegion
zombie/iso/areas/isoregion/regions/IsoWorldRegion
zombie/iso/areas/IsoRoom
zombie/iso/areas/NonPvpZone
zombie/iso/areas/SafeHouse
zombie/iso/BentFences
zombie/iso/BrokenFences
zombie/iso/BuildingDef
zombie/iso/ContainerOverlays
zombie/iso/fboRenderChunk/FBORenderChunk
zombie/iso/fboRenderChunk/FBORenderTracerEffects
zombie/iso/FishSchoolManager
zombie/iso/IsoButcherHook
zombie/iso/IsoCamera
zombie/iso/IsoCell
zombie/iso/IsoChunk
zombie/iso/IsoChunkMap
zombie/iso/IsoDirections
zombie/iso/IsoDirectionSet
zombie/iso/IsoGridSquare
zombie/iso/IsoHeatSource
zombie/iso/IsoLightSource
zombie/iso/IsoLot
zombie/iso/IsoLuaMover
zombie/iso/IsoMarkers
zombie/iso/IsoMarkers$IsoMarker
zombie/iso/IsoMetaCell
zombie/iso/IsoMetaChunk
zombie/iso/IsoMetaGrid
zombie/iso/IsoMovingObject
zombie/iso/IsoObject
zombie/iso/IsoObjectPicker
zombie/iso/IsoPuddles
zombie/iso/IsoPuddles$PuddlesFloat
zombie/iso/IsoPushableObject
zombie/iso/IsoUtils
zombie/iso/IsoWaterGeometry
zombie/iso/IsoWorld
zombie/iso/ISWorldObjectContextMenuLogic
zombie/iso/LosUtil
zombie/iso/MetaObject
zombie/iso/objects/GridSquareEdge
zombie/iso/objects/GridSquareEdgeFacingDirection
zombie/iso/objects/interfaces/BarricadeAble
zombie/iso/objects/IsoAnimalTrack
zombie/iso/objects/IsoBarbecue
zombie/iso/objects/IsoBarricade
zombie/iso/objects/IsoBrokenGlass
zombie/iso/objects/IsoCarBatteryCharger
zombie/iso/objects/IsoClothingDryer
zombie/iso/objects/IsoClothingWasher
zombie/iso/objects/IsoCombinationWasherDryer
zombie/iso/objects/IsoCompost
zombie/iso/objects/IsoCurtain
zombie/iso/objects/IsoDeadBody
zombie/iso/objects/IsoDoor
zombie/iso/objects/IsoFeedingTrough
zombie/iso/objects/IsoFire
zombie/iso/objects/IsoFireManager
zombie/iso/objects/IsoFireplace
zombie/iso/objects/IsoGenerator
zombie/iso/objects/IsoHutch
zombie/iso/objects/IsoHutch$NestBox
zombie/iso/objects/IsoJukebox
zombie/iso/objects/IsoLightSwitch
zombie/iso/objects/IsoMannequin
zombie/iso/objects/IsoMolotovCocktail
zombie/iso/objects/IsoRadio
zombie/iso/objects/IsoStackedWasherDryer
zombie/iso/objects/IsoStove
zombie/iso/objects/IsoTelevision
zombie/iso/objects/IsoThumpable
zombie/iso/objects/IsoTrap
zombie/iso/objects/IsoTree
zombie/iso/objects/IsoWaveSignal
zombie/iso/objects/IsoWheelieBin
zombie/iso/objects/IsoWindow
zombie/iso/objects/IsoWindowFrame
zombie/iso/objects/IsoWorldInventoryObject
zombie/iso/objects/IsoZombieGiblets
zombie/iso/objects/ObjectRenderEffects
zombie/iso/objects/RainManager
zombie/iso/RoomDef
zombie/iso/RoomDef$RoomRect
zombie/iso/SearchMode
zombie/iso/SearchMode$PlayerSearchMode
zombie/iso/SearchMode$SearchModeFloat
zombie/iso/SliceY
zombie/iso/SpriteDetails/IsoFlagType
zombie/iso/SpriteDetails/IsoObjectType
zombie/iso/sprite/IsoSprite
zombie/iso/sprite/IsoSpriteGrid
zombie/iso/sprite/IsoSpriteInstance
zombie/iso/sprite/IsoSpriteManager
zombie/iso/SpriteModel
zombie/iso/TileOverlays
zombie/iso/Vector2
zombie/iso/Vector3
zombie/iso/weather/ClimateColorInfo
zombie/iso/weather/ClimateForecaster
zombie/iso/weather/ClimateForecaster$DayForecast
zombie/iso/weather/ClimateForecaster$ForecastValue
zombie/iso/weather/ClimateHistory
zombie/iso/weather/ClimateManager
zombie/iso/weather/ClimateManager$AirFront
zombie/iso/weather/ClimateManager$ClimateBool
zombie/iso/weather/ClimateManager$ClimateColor
zombie/iso/weather/ClimateManager$ClimateFloat
zombie/iso/weather/ClimateManager$DayInfo
zombie/iso/weather/ClimateMoon
zombie/iso/weather/ClimateValues
zombie/iso/weather/fog/ImprovedFog
zombie/iso/weather/fx/IsoWeatherFX
zombie/iso/weather/Temperature
zombie/iso/weather/ThunderStorm
zombie/iso/weather/ThunderStorm$ThunderCloud
zombie/iso/weather/WeatherPeriod
zombie/iso/weather/WeatherPeriod$StrLerpVal
zombie/iso/weather/WeatherPeriod$WeatherStage
zombie/iso/weather/WorldFlares
zombie/iso/weather/WorldFlares$Flare
zombie/iso/worldgen/WorldGenParams
zombie/iso/worldgen/WorldGenUtils
zombie/iso/WorldMarkers
zombie/iso/WorldMarkers$DirectionArrow
zombie/iso/WorldMarkers$GridSquareMarker
zombie/iso/WorldMarkers$PlayerHomingPoint
zombie/iso/zones/Trigger
zombie/iso/zones/VehicleZone
zombie/iso/zones/Zone
zombie/Lua/LuaEventManager
zombie/Lua/LuaManager
zombie/Lua/LuaManager$Exposer
zombie/Lua/LuaManager$GlobalObject
zombie/Lua/LuaManager$GlobalObject$LuaFileWriter
zombie/Lua/MapObjects
zombie/MapGroups
zombie/modding/ActiveMods
zombie/network/Account
zombie/network/DBBannedIP
zombie/network/DBBannedSteamID
zombie/network/DBResult
zombie/network/DBTicket
zombie/network/fields/ContainerID
zombie/network/fields/ContainerID$ContainerType
zombie/network/NetworkAIParams
zombie/network/packets/BodyPartSyncPacket
zombie/network/packets/NetTimedActionPacket
zombie/network/packets/SyncPlayerStatsPacket
zombie/network/PVPLogTool
zombie/network/PVPLogTool$PVPEvent
zombie/network/Server
zombie/network/ServerOptions
zombie/network/ServerOptions$BooleanServerOption
zombie/network/ServerOptions$DoubleServerOption
zombie/network/ServerOptions$EnumServerOption
zombie/network/ServerOptions$IntegerServerOption
zombie/network/ServerOptions$StringServerOption
zombie/network/ServerOptions$TextServerOption
zombie/network/ServerSettings
zombie/network/ServerSettingsManager
zombie/network/Userlog
zombie/network/Userlog$UserlogType
zombie/network/WarManager
zombie/network/WarManager$State
zombie/network/WarManager$War
zombie/pathfind/PathFindBehavior2
zombie/pathfind/PathFindBehavior2$BehaviorResult
zombie/popman/ZombiePopulationRenderer
zombie/popman/ZombiePopulationRenderer$BooleanDebugOption
zombie/radio/ChannelCategory
zombie/radio/devices/DeviceData
zombie/radio/devices/DevicePresets
zombie/radio/devices/PresetEntry
zombie/radio/devices/WaveSignalDevice
zombie/radio/media/MediaData
zombie/radio/media/MediaData$MediaLineData
zombie/radio/media/RecordedMedia
zombie/radio/RadioAPI
zombie/radio/RadioData
zombie/radio/scripting/DynamicRadioChannel
zombie/radio/scripting/RadioBroadCast
zombie/radio/scripting/RadioChannel
zombie/radio/scripting/RadioLine
zombie/radio/scripting/RadioScript
zombie/radio/scripting/RadioScript$ExitOption
zombie/radio/scripting/RadioScriptManager
zombie/radio/StorySounds/DataPoint
zombie/radio/StorySounds/EventSound
zombie/radio/StorySounds/SLSoundManager
zombie/radio/StorySounds/StorySound
zombie/radio/StorySounds/StorySoundEvent
zombie/radio/ZomboidRadio
zombie/randomizedWorld/randomizedBuilding/RandomizedBuildingBase
zombie/randomizedWorld/randomizedBuilding/RBBar
zombie/randomizedWorld/randomizedBuilding/RBBarn
zombie/randomizedWorld/randomizedBuilding/RBBasic
zombie/randomizedWorld/randomizedBuilding/RBBurnt
zombie/randomizedWorld/randomizedBuilding/RBBurntCorpse
zombie/randomizedWorld/randomizedBuilding/RBBurntFireman
zombie/randomizedWorld/randomizedBuilding/RBCafe
zombie/randomizedWorld/randomizedBuilding/RBClinic
zombie/randomizedWorld/randomizedBuilding/RBDorm
zombie/randomizedWorld/randomizedBuilding/RBGunstoreSiege
zombie/randomizedWorld/randomizedBuilding/RBHairSalon
zombie/randomizedWorld/randomizedBuilding/RBHeatBreakAfternoon
zombie/randomizedWorld/randomizedBuilding/RBJackieJaye
zombie/randomizedWorld/randomizedBuilding/RBJoanHartford
zombie/randomizedWorld/randomizedBuilding/RBJudge
zombie/randomizedWorld/randomizedBuilding/RBKateAndBaldspot
zombie/randomizedWorld/randomizedBuilding/RBLooted
zombie/randomizedWorld/randomizedBuilding/RBMayorWestPoint
zombie/randomizedWorld/randomizedBuilding/RBNolans
zombie/randomizedWorld/randomizedBuilding/RBOffice
zombie/randomizedWorld/randomizedBuilding/RBOther
zombie/randomizedWorld/randomizedBuilding/RBPileOCrepe
zombie/randomizedWorld/randomizedBuilding/RBPizzaWhirled
zombie/randomizedWorld/randomizedBuilding/RBPoliceSiege
zombie/randomizedWorld/randomizedBuilding/RBReverend
zombie/randomizedWorld/randomizedBuilding/RBSafehouse
zombie/randomizedWorld/randomizedBuilding/RBSchool
zombie/randomizedWorld/randomizedBuilding/RBShopLooted
zombie/randomizedWorld/randomizedBuilding/RBSpiffo
zombie/randomizedWorld/randomizedBuilding/RBStripclub
zombie/randomizedWorld/randomizedBuilding/RBTrashed
zombie/randomizedWorld/randomizedBuilding/RBTwiggy
zombie/randomizedWorld/randomizedBuilding/RBWoodcraft
zombie/randomizedWorld/randomizedDeadSurvivor/RandomizedDeadSurvivorBase
zombie/randomizedWorld/randomizedDeadSurvivor/RDSBanditRaid
zombie/randomizedWorld/randomizedDeadSurvivor/RDSBandPractice
zombie/randomizedWorld/randomizedDeadSurvivor/RDSBathroomZed
zombie/randomizedWorld/randomizedDeadSurvivor/RDSBedroomZed
zombie/randomizedWorld/randomizedDeadSurvivor/RDSBleach
zombie/randomizedWorld/randomizedDeadSurvivor/RDSCorpsePsycho
zombie/randomizedWorld/randomizedDeadSurvivor/RDSDeadDrunk
zombie/randomizedWorld/randomizedDeadSurvivor/RDSDevouredByRats
zombie/randomizedWorld/randomizedDeadSurvivor/RDSFootballNight
zombie/randomizedWorld/randomizedDeadSurvivor/RDSGrouchos
zombie/randomizedWorld/randomizedDeadSurvivor/RDSGunmanInBathroom
zombie/randomizedWorld/randomizedDeadSurvivor/RDSGunslinger
zombie/randomizedWorld/randomizedDeadSurvivor/RDSHenDo
zombie/randomizedWorld/randomizedDeadSurvivor/RDSHockeyPsycho
zombie/randomizedWorld/randomizedDeadSurvivor/RDSHouseParty
zombie/randomizedWorld/randomizedDeadSurvivor/RDSPokerNight
zombie/randomizedWorld/randomizedDeadSurvivor/RDSPoliceAtHouse
zombie/randomizedWorld/randomizedDeadSurvivor/RDSPrisonEscape
zombie/randomizedWorld/randomizedDeadSurvivor/RDSPrisonEscapeWithPolice
zombie/randomizedWorld/randomizedDeadSurvivor/RDSRatInfested
zombie/randomizedWorld/randomizedDeadSurvivor/RDSRatKing
zombie/randomizedWorld/randomizedDeadSurvivor/RDSRatWar
zombie/randomizedWorld/randomizedDeadSurvivor/RDSResourceGarage
zombie/randomizedWorld/randomizedDeadSurvivor/RDSRPGNight
zombie/randomizedWorld/randomizedDeadSurvivor/RDSSkeletonPsycho
zombie/randomizedWorld/randomizedDeadSurvivor/RDSSpecificProfession
zombie/randomizedWorld/randomizedDeadSurvivor/RDSStagDo
zombie/randomizedWorld/randomizedDeadSurvivor/RDSStudentNight
zombie/randomizedWorld/randomizedDeadSurvivor/RDSSuicidePact
zombie/randomizedWorld/randomizedDeadSurvivor/RDSTinFoilHat
zombie/randomizedWorld/randomizedDeadSurvivor/RDSZombieLockedBathroom
zombie/randomizedWorld/randomizedDeadSurvivor/RDSZombiesEating
zombie/randomizedWorld/randomizedVehicleStory/RandomizedVehicleStoryBase
zombie/randomizedWorld/randomizedVehicleStory/RVSAmbulanceCrash
zombie/randomizedWorld/randomizedVehicleStory/RVSAnimalOnRoad
zombie/randomizedWorld/randomizedVehicleStory/RVSAnimalTrailerOnRoad
zombie/randomizedWorld/randomizedVehicleStory/RVSBanditRoad
zombie/randomizedWorld/randomizedVehicleStory/RVSBurntCar
zombie/randomizedWorld/randomizedVehicleStory/RVSCarCrash
zombie/randomizedWorld/randomizedVehicleStory/RVSCarCrashCorpse
zombie/randomizedWorld/randomizedVehicleStory/RVSCarCrashDeer
zombie/randomizedWorld/randomizedVehicleStory/RVSChangingTire
zombie/randomizedWorld/randomizedVehicleStory/RVSConstructionSite
zombie/randomizedWorld/randomizedVehicleStory/RVSCrashHorde
zombie/randomizedWorld/randomizedVehicleStory/RVSDeadEnd
zombie/randomizedWorld/randomizedVehicleStory/RVSFlippedCrash
zombie/randomizedWorld/randomizedVehicleStory/RVSHerdOnRoad
zombie/randomizedWorld/randomizedVehicleStory/RVSPlonkies
zombie/randomizedWorld/randomizedVehicleStory/RVSPoliceBlockade
zombie/randomizedWorld/randomizedVehicleStory/RVSPoliceBlockadeShooting
zombie/randomizedWorld/randomizedVehicleStory/RVSRegionalProfessionVehicle
zombie/randomizedWorld/randomizedVehicleStory/RVSRichJerk
zombie/randomizedWorld/randomizedVehicleStory/RVSRoadKill
zombie/randomizedWorld/randomizedVehicleStory/RVSRoadKillSmall
zombie/randomizedWorld/randomizedVehicleStory/RVSTrailerCrash
zombie/randomizedWorld/randomizedVehicleStory/RVSUtilityVehicle
zombie/randomizedWorld/RandomizedWorldBase
zombie/randomizedWorld/randomizedZoneStory/RandomizedZoneStoryBase
zombie/randomizedWorld/randomizedZoneStory/RZJackieJaye
zombie/randomizedWorld/randomizedZoneStory/RZSAttachedAnimal
zombie/randomizedWorld/randomizedZoneStory/RZSBaseball
zombie/randomizedWorld/randomizedZoneStory/RZSBBQParty
zombie/randomizedWorld/randomizedZoneStory/RZSBeachParty
zombie/randomizedWorld/randomizedZoneStory/RZSBurntWreck
zombie/randomizedWorld/randomizedZoneStory/RZSBuryingCamp
zombie/randomizedWorld/randomizedZoneStory/RZSCampsite
zombie/randomizedWorld/randomizedZoneStory/RZSCharcoalBurner
zombie/randomizedWorld/randomizedZoneStory/RZSDean
zombie/randomizedWorld/randomizedZoneStory/RZSDuke
zombie/randomizedWorld/randomizedZoneStory/RZSEscapedAnimal
zombie/randomizedWorld/randomizedZoneStory/RZSEscapedHerd
zombie/randomizedWorld/randomizedZoneStory/RZSFishingTrip
zombie/randomizedWorld/randomizedZoneStory/RZSForestCamp
zombie/randomizedWorld/randomizedZoneStory/RZSForestCampEaten
zombie/randomizedWorld/randomizedZoneStory/RZSFrankHemingway
zombie/randomizedWorld/randomizedZoneStory/RZSHermitCamp
zombie/randomizedWorld/randomizedZoneStory/RZSHillbillyHoedown
zombie/randomizedWorld/randomizedZoneStory/RZSHogWild
zombie/randomizedWorld/randomizedZoneStory/RZSHunterCamp
zombie/randomizedWorld/randomizedZoneStory/RZSKirstyKormick
zombie/randomizedWorld/randomizedZoneStory/RZSMurderScene
zombie/randomizedWorld/randomizedZoneStory/RZSMusicFest
zombie/randomizedWorld/randomizedZoneStory/RZSMusicFestStage
zombie/randomizedWorld/randomizedZoneStory/RZSNastyMattress
zombie/randomizedWorld/randomizedZoneStory/RZSOccultActivity
zombie/randomizedWorld/randomizedZoneStory/RZSOldFirepit
zombie/randomizedWorld/randomizedZoneStory/RZSOldShelter
zombie/randomizedWorld/randomizedZoneStory/RZSOrphanedFawn
zombie/randomizedWorld/randomizedZoneStory/RZSRangerSmith
zombie/randomizedWorld/randomizedZoneStory/RZSRockerParty
zombie/randomizedWorld/randomizedZoneStory/RZSSadCamp
zombie/randomizedWorld/randomizedZoneStory/RZSSexyTime
zombie/randomizedWorld/randomizedZoneStory/RZSSirTwiggy
zombie/randomizedWorld/randomizedZoneStory/RZSSurvivalistCamp
zombie/randomizedWorld/randomizedZoneStory/RZSTragicPicnic
zombie/randomizedWorld/randomizedZoneStory/RZSTrapperCamp
zombie/randomizedWorld/randomizedZoneStory/RZSVanCamp
zombie/randomizedWorld/randomizedZoneStory/RZSWasteDump
zombie/randomizedWorld/randomizedZoneStory/RZSWaterPump
zombie/SandboxOptions
zombie/SandboxOptions$BooleanSandboxOption
zombie/SandboxOptions$DoubleSandboxOption
zombie/SandboxOptions$EnumSandboxOption
zombie/SandboxOptions$IntegerSandboxOption
zombie/SandboxOptions$StringSandboxOption
zombie/scripting/entity/components/attributes/AttributesScript
zombie/scripting/entity/components/contextmenuconfig/ContextMenuConfigScript
zombie/scripting/entity/components/contextmenuconfig/ContextMenuConfigScript$EntryScript
zombie/scripting/entity/components/crafting/CraftBenchScript
zombie/scripting/entity/components/crafting/CraftLogicScript
zombie/scripting/entity/components/crafting/CraftRecipe
zombie/scripting/entity/components/crafting/CraftRecipe$RequiredSkill
zombie/scripting/entity/components/crafting/CraftRecipe$XpAward
zombie/scripting/entity/components/crafting/CraftRecipeComponentScript
zombie/scripting/entity/components/crafting/FurnaceLogicScript
zombie/scripting/entity/components/crafting/InputScript
zombie/scripting/entity/components/crafting/MashingLogicScript
zombie/scripting/entity/components/crafting/OutputScript
zombie/scripting/entity/components/crafting/WallCoveringConfigScript
zombie/scripting/entity/ComponentScript
zombie/scripting/entity/components/fluids/FluidContainerScript
zombie/scripting/entity/components/fluids/FluidContainerScript$FluidScript
zombie/scripting/entity/components/lua/LuaComponentScript
zombie/scripting/entity/components/parts/PartsScript
zombie/scripting/entity/components/signals/SignalsScript
zombie/scripting/entity/components/spriteconfig/SpriteConfigScript
zombie/scripting/entity/components/spriteconfig/SpriteConfigScript$FaceScript
zombie/scripting/entity/components/spriteconfig/SpriteConfigScript$TileScript
zombie/scripting/entity/components/spriteconfig/SpriteConfigScript$XRow
zombie/scripting/entity/components/spriteconfig/SpriteConfigScript$ZLayer
zombie/scripting/entity/components/test/TestComponentScript
zombie/scripting/entity/components/ui/UiConfigScript
zombie/scripting/entity/GameEntityScript
zombie/scripting/entity/GameEntityTemplate
zombie/scripting/itemConfig/ItemConfig
zombie/scripting/logic/ItemCodeOnCreate
zombie/scripting/logic/ItemCodeOnTest
zombie/scripting/logic/RecipeCodeOnCooked
zombie/scripting/logic/RecipeCodeOnCreate
zombie/scripting/logic/RecipeCodeOnEat
zombie/scripting/logic/RecipeCodeOnTest
zombie/scripting/objects/ActionSoundTime
zombie/scripting/objects/AmmoType
zombie/scripting/objects/AnimationsMesh
zombie/scripting/objects/BaseScriptObject
zombie/scripting/objects/Brochure
zombie/scripting/objects/CharacterProfession
zombie/scripting/objects/CharacterTrait
zombie/scripting/objects/CraftRecipeGroup
zombie/scripting/objects/DigType
zombie/scripting/objects/EnergyDefinitionScript
zombie/scripting/objects/EvolvedRecipe
zombie/scripting/objects/Fixing
zombie/scripting/objects/Fixing$Fixer
zombie/scripting/objects/Fixing$FixerSkill
zombie/scripting/objects/Flier
zombie/scripting/objects/FluidDefinitionScript
zombie/scripting/objects/FluidFilterScript
zombie/scripting/objects/GameSoundScript
zombie/scripting/objects/Item
zombie/scripting/objects/ItemBodyLocation
zombie/scripting/objects/ItemFilterScript
zombie/scripting/objects/ItemKey
zombie/scripting/objects/ItemKey$AlarmClock
zombie/scripting/objects/ItemKey$AlarmClockClothing
zombie/scripting/objects/ItemKey$Animal
zombie/scripting/objects/ItemKey$Clothing
zombie/scripting/objects/ItemKey$Container
zombie/scripting/objects/ItemKey$Drainable
zombie/scripting/objects/ItemKey$Food
zombie/scripting/objects/ItemKey$Key
zombie/scripting/objects/ItemKey$Literature
zombie/scripting/objects/ItemKey$Map
zombie/scripting/objects/ItemKey$Moveable
zombie/scripting/objects/ItemKey$Normal
zombie/scripting/objects/ItemKey$Radio
zombie/scripting/objects/ItemKey$Weapon
zombie/scripting/objects/ItemKey$WeaponPart
zombie/scripting/objects/ItemRecipe
zombie/scripting/objects/ItemTag
zombie/scripting/objects/ItemType
zombie/scripting/objects/MannequinScript
zombie/scripting/objects/ModelAttachment
zombie/scripting/objects/ModelKey
zombie/scripting/objects/ModelScript
zombie/scripting/objects/MoodleType
zombie/scripting/objects/MovableRecipe
zombie/scripting/objects/Newspaper
zombie/scripting/objects/PhysicsShapeScript
zombie/scripting/objects/Recipe
zombie/scripting/objects/Recipe$RequiredSkill
zombie/scripting/objects/Recipe$Result
zombie/scripting/objects/Recipe$Source
zombie/scripting/objects/Registries
zombie/scripting/objects/Registry
zombie/scripting/objects/ResourceLocation
zombie/scripting/objects/ScriptModule
zombie/scripting/objects/SoundTimelineScript
zombie/scripting/objects/StringListScript
zombie/scripting/objects/TimedActionScript
zombie/scripting/objects/UniqueRecipe
zombie/scripting/objects/VehiclePartModel
zombie/scripting/objects/VehicleScript
zombie/scripting/objects/VehicleScript$Area
zombie/scripting/objects/VehicleScript$Model
zombie/scripting/objects/VehicleScript$Part
zombie/scripting/objects/VehicleScript$Passenger
zombie/scripting/objects/VehicleScript$PhysicsShape
zombie/scripting/objects/VehicleScript$Position
zombie/scripting/objects/VehicleScript$Wheel
zombie/scripting/objects/VehicleTemplate
zombie/scripting/objects/WallCoveringType
zombie/scripting/objects/WeaponCategory
zombie/scripting/objects/WeaponReloadType
zombie/scripting/objects/XuiColorsScript
zombie/scripting/objects/XuiConfigScript
zombie/scripting/objects/XuiLayoutScript
zombie/scripting/objects/XuiSkinScript
zombie/scripting/ScriptManager
zombie/scripting/ScriptType
zombie/scripting/ui/TextAlign
zombie/scripting/ui/VectorPosAlign
zombie/scripting/ui/XuiAutoApply
zombie/scripting/ui/XuiLuaStyle
zombie/scripting/ui/XuiLuaStyle$XuiBoolean
zombie/scripting/ui/XuiLuaStyle$XuiColor
zombie/scripting/ui/XuiLuaStyle$XuiDouble
zombie/scripting/ui/XuiLuaStyle$XuiFontType
zombie/scripting/ui/XuiLuaStyle$XuiString
zombie/scripting/ui/XuiLuaStyle$XuiStringList
zombie/scripting/ui/XuiLuaStyle$XuiTexture
zombie/scripting/ui/XuiLuaStyle$XuiTranslateString
zombie/scripting/ui/XuiLuaStyle$XuiVar
zombie/scripting/ui/XuiManager
zombie/scripting/ui/XuiReference
zombie/scripting/ui/XuiScript
zombie/scripting/ui/XuiScript$XuiBoolean
zombie/scripting/ui/XuiScript$XuiColor
zombie/scripting/ui/XuiScript$XuiDouble
zombie/scripting/ui/XuiScript$XuiFloat
zombie/scripting/ui/XuiScript$XuiFontType
zombie/scripting/ui/XuiScript$XuiFunction
zombie/scripting/ui/XuiScript$XuiInteger
zombie/scripting/ui/XuiScript$XuiSpacing
zombie/scripting/ui/XuiScript$XuiString
zombie/scripting/ui/XuiScript$XuiStringList
zombie/scripting/ui/XuiScript$XuiTextAlign
zombie/scripting/ui/XuiScript$XuiTexture
zombie/scripting/ui/XuiScript$XuiTranslateString
zombie/scripting/ui/XuiScript$XuiUnit
zombie/scripting/ui/XuiScript$XuiVar
zombie/scripting/ui/XuiScript$XuiVector
zombie/scripting/ui/XuiScript$XuiVectorPosAlign
zombie/scripting/ui/XuiScriptType
zombie/scripting/ui/XuiSkin
zombie/scripting/ui/XuiSkin$ComponentUiStyle
zombie/scripting/ui/XuiSkin$EntityUiStyle
zombie/scripting/ui/XuiTableScript
zombie/scripting/ui/XuiTableScript$XuiTableCellScript
zombie/scripting/ui/XuiTableScript$XuiTableColumnScript
zombie/scripting/ui/XuiTableScript$XuiTableRowScript
zombie/scripting/ui/XuiVarType
zombie/seams/SeamManager
zombie/seating/SeatingManager
zombie/SoundManager
zombie/SoundManager$AmbientSoundEffect
zombie/spriteModel/SpriteModelManager
zombie/SystemDisabler
zombie/text/templating/ReplaceProviderCharacter
zombie/text/templating/TemplateText
zombie/tileDepth/TileDepthTexture
zombie/tileDepth/TileDepthTextureAssignmentManager
zombie/tileDepth/TileDepthTextureManager
zombie/tileDepth/TileDepthTextures
zombie/tileDepth/TileGeometryManager
zombie/tileDepth/TilesetDepthTexture
zombie/ui/ActionProgressBar
zombie/ui/AtomUI
zombie/ui/AtomUIMap
zombie/ui/AtomUIText
zombie/ui/AtomUITextEntry
zombie/ui/AtomUITexture
zombie/ui/Clock
zombie/ui/ModalDialog
zombie/ui/MoodlesUI
zombie/ui/NewHealthPanel
zombie/ui/ObjectTooltip
zombie/ui/ObjectTooltip$Layout
zombie/ui/ObjectTooltip$LayoutItem
zombie/ui/RadarPanel
zombie/ui/RadialMenu
zombie/ui/RadialProgressBar
zombie/ui/SpeedControls
zombie/ui/TextDrawObject
zombie/ui/TextManager
zombie/ui/UI3DModel
zombie/ui/UIDebugConsole
zombie/ui/UIElement
zombie/ui/UIFont
zombie/ui/UIManager
zombie/ui/UITextBox2
zombie/ui/UITransition
zombie/ui/VehicleGauge
zombie/util/list/PZArrayList
zombie/util/list/PZUnmodifiableList
zombie/util/PZCalendar
zombie/vehicles/BaseVehicle
zombie/vehicles/EditVehicleState
zombie/vehicles/UI3DScene
zombie/vehicles/VehicleDoor
zombie/vehicles/VehicleEngineRPM
zombie/vehicles/VehicleLight
zombie/vehicles/VehiclePart
zombie/vehicles/VehicleType
zombie/vehicles/VehicleWindow
zombie/vehicles/VirtualVehicle
zombie/VirtualZombieManager
zombie/worldMap/streets/StreetPoints
zombie/worldMap/streets/WorldMapStreet
zombie/worldMap/UIWorldMap
zombie/worldMap/WorldMapVisitedServer
zombie/world/moddata/ModData
zombie/WorldSoundManager
zombie/WorldSoundManager$WorldSound

```

## Appendix E — Game consumers referencing se/krka/kahlua

```text
zombie.ai.states.ClimbOverFenceState
zombie.ai.states.GrappledThrownIntoContainerState
zombie.ai.states.PlayerDraggingCorpse
zombie.ai.states.SwipeStatePlayer
zombie.audio.MusicIntensityConfig
zombie.audio.MusicThreatConfig
zombie.basements.BasementsV1
zombie.buildingRooms.BuildingRoomsEditor
zombie.characters.animals.AnimalDefinitions
zombie.characters.animals.AnimalGenomeDefinitions
zombie.characters.animals.AnimalPart
zombie.characters.animals.AnimalPartsDefinitions
zombie.characters.animals.AnimalTracksDefinitions
zombie.characters.animals.AnimalTracksDefinitions$AnimalTracksType
zombie.characters.animals.AnimalZone
zombie.characters.animals.datas.AnimalBreed
zombie.characters.animals.IsoAnimal
zombie.characters.animals.MigrationGroupDefinitions
zombie.characters.AttachedItems.AttachedWeaponDefinitions
zombie.characters.BodyDamage.BodyDamage
zombie.characters.BodyDamage.Fitness
zombie.characters.BodyDamage.Fitness$FitnessExercise
zombie.characters.CharacterTimedActions.LuaTimedAction
zombie.characters.CharacterTimedActions.LuaTimedActionNew
zombie.characters.HairOutfitDefinitions
zombie.characters.IsoGameCharacter
zombie.characters.IsoPlayer
zombie.characters.IsoZombie
zombie.characters.skills.CustomPerks
zombie.characters.SurvivorDesc
zombie.characters.UnderwearDefinition
zombie.characters.ZombiesZoneDefinition
zombie.core.ActionManager
zombie.core.BuildAction
zombie.core.Core
zombie.core.CreditsRole
zombie.core.FishingAction
zombie.core.input.Input
zombie.core.NetTimedAction
zombie.core.opengl.RenderThread
zombie.core.raknet.VoiceManager
zombie.core.raknet.VoiceManager$1
zombie.core.raknet.VoiceManager$2
zombie.core.raknet.VoiceManager$3
zombie.core.skinnedmodel.population.DefaultClothing
zombie.core.skinnedmodel.visual.AnimalVisual
zombie.core.stash.Stash
zombie.core.stash.StashAnnotation
zombie.core.stash.StashSystem
zombie.core.Transaction
zombie.core.znet.ServerBrowser
zombie.core.znet.SteamWorkshopItem
zombie.debug.debugWindows.LuaPanel
zombie.entity.components.build.BuildLogic
zombie.entity.components.crafting.BaseCraftingLogic
zombie.entity.components.crafting.CraftLogicUILogic
zombie.entity.components.crafting.recipe.CraftRecipeData
zombie.entity.components.crafting.recipe.CraftRecipeManager
zombie.entity.components.crafting.recipe.HandcraftLogic
zombie.gameStates.AnimationViewerState
zombie.gameStates.AttachmentEditorState
zombie.gameStates.DebugChunkState
zombie.gameStates.DebugGlobalObjectState
zombie.gameStates.GameLoadingState
zombie.gameStates.GameLoadingState$1
zombie.gameStates.SeamEditorState
zombie.gameStates.SpriteModelEditorState
zombie.gameStates.TileGeometryState
zombie.GameTime
zombie.GameWindow
zombie.gizmo.Gizmo
zombie.gizmo.RotateGizmo
zombie.gizmo.TranslateGizmo
zombie.globalObjects.CGlobalObjectNetwork
zombie.globalObjects.CGlobalObjects
zombie.globalObjects.CGlobalObjectSystem
zombie.globalObjects.GlobalObject
zombie.globalObjects.GlobalObjectSystem
zombie.globalObjects.SGlobalObject
zombie.globalObjects.SGlobalObjectNetwork
zombie.globalObjects.SGlobalObjects
zombie.globalObjects.SGlobalObjectSystem
zombie.input.GameKeyboard
zombie.inventory.InventoryItem
zombie.inventory.InventoryItemFactory
zombie.inventory.ItemContainer
zombie.inventory.ItemContainer$EvalArgComparator
zombie.inventory.ItemContainer$EvalArgPredicate
zombie.inventory.ItemContainer$EvalComparator
zombie.inventory.ItemContainer$EvalPredicate
zombie.inventory.ItemContainer$TagEvalArgPredicate
zombie.inventory.ItemContainer$TagEvalPredicate
zombie.inventory.ItemContainer$TypeEvalArgPredicate
zombie.inventory.ItemContainer$TypeEvalPredicate
zombie.inventory.ItemPickerJava
zombie.inventory.types.Clothing
zombie.inventory.types.DrainableComboItem
zombie.inventory.types.Food
zombie.inventory.types.HandWeapon
zombie.inventory.types.Literature
zombie.inventory.types.Moveable
zombie.inventory.types.WeaponPart
zombie.iso.areas.SafeHouse
zombie.iso.BentFences
zombie.iso.BrokenFences
zombie.iso.BuildingDef
zombie.iso.ContainerOverlays
zombie.iso.fboRenderChunk.FBORenderCell
zombie.iso.FishSchoolManager
zombie.iso.IsoButcherHook
zombie.iso.IsoCell
zombie.iso.IsoGridSquare
zombie.iso.IsoLuaMover
zombie.iso.IsoMarkers
zombie.iso.IsoMarkers$IsoMarker
zombie.iso.IsoMetaCell
zombie.iso.IsoMetaGrid
zombie.iso.IsoMovingObject
zombie.iso.IsoObject
zombie.iso.IsoWorld
zombie.iso.ISWorldObjectContextMenuLogic
zombie.iso.objects.ClothingDryerLogic
zombie.iso.objects.ClothingWasherLogic
zombie.iso.objects.interfaces.IClothingWasherDryerLogic
zombie.iso.objects.IsoBarbecue
zombie.iso.objects.IsoBarricade
zombie.iso.objects.IsoClothingDryer
zombie.iso.objects.IsoClothingWasher
zombie.iso.objects.IsoCombinationWasherDryer
zombie.iso.objects.IsoDeadBody
zombie.iso.objects.IsoDoor
zombie.iso.objects.IsoFeedingTrough
zombie.iso.objects.IsoFire
zombie.iso.objects.IsoFireplace
zombie.iso.objects.IsoGenerator
zombie.iso.objects.IsoHutch
zombie.iso.objects.IsoMannequin
zombie.iso.objects.IsoMannequin$MannequinZone
zombie.iso.objects.IsoStackedWasherDryer
zombie.iso.objects.IsoThumpable
zombie.iso.objects.IsoTree
zombie.iso.objects.IsoWorldInventoryObject
zombie.iso.SpawnPoints
zombie.iso.TileOverlays
zombie.iso.weather.ClimateManager
zombie.iso.weather.fx.WeatherFxMask
zombie.iso.worldgen.maps.BiomeMap
zombie.iso.worldgen.WorldGenChunk
zombie.iso.worldgen.WorldGenReader
zombie.iso.worldgen.WorldGenUtils
zombie.iso.worldgen.zombie.ZombieVoronoi
zombie.iso.worldgen.zombie.ZombieVoronoiReader
zombie.iso.worldgen.zones.WorldGenZone
zombie.iso.worldgen.zones.ZoneGenerator
zombie.iso.zones.Trigger
zombie.iso.zones.VehicleZone
zombie.Lua.Event
zombie.Lua.Event$Add
zombie.Lua.Event$Remove
zombie.Lua.KahluaArrayConverter
zombie.Lua.KahluaArrayConverter$1
zombie.Lua.KahluaArrayConverter$2
zombie.Lua.KahluaNumberConverter
zombie.Lua.KahluaNumberConverter$1
zombie.Lua.KahluaNumberConverter$2
zombie.Lua.KahluaNumberConverter$3
zombie.Lua.KahluaNumberConverter$4
zombie.Lua.KahluaNumberConverter$5
zombie.Lua.KahluaNumberConverter$6
zombie.Lua.KahluaNumberConverter$7
zombie.Lua.KahluaNumberConverter$CharacterToLuaConverter
zombie.Lua.KahluaNumberConverter$NumberToLuaConverter
zombie.Lua.LuaBackendClass
zombie.Lua.LuaEventManager
zombie.Lua.LuaHookManager
zombie.Lua.LuaManager
zombie.Lua.LuaManager$Exposer
zombie.Lua.LuaManager$GlobalObject
zombie.Lua.LuaManager$GlobalObject$ItemQuery
zombie.Lua.LuaManager$GlobalObject$TimSortComparator
zombie.Lua.MapObjects
zombie.Lua.MapObjects$Callback
zombie.network.CoopMaster
zombie.network.CoopMaster$1
zombie.network.CoopMaster$10
zombie.network.CoopMaster$11
zombie.network.CoopMaster$12
zombie.network.CoopMaster$2
zombie.network.CoopMaster$3
zombie.network.CoopMaster$4
zombie.network.CoopMaster$5
zombie.network.CoopMaster$6
zombie.network.CoopMaster$7
zombie.network.CoopMaster$8
zombie.network.CoopMaster$9
zombie.network.fields.vehicle.VehiclePartModData
zombie.network.GameClient
zombie.network.GameServer
zombie.network.packets.BuildActionPacket
zombie.network.packets.character.AnimalCommandPacket
zombie.network.packets.character.CreatePlayerPacket
zombie.network.packets.FishingActionPacket
zombie.network.packets.foraging.ForagePoolPacket
zombie.network.packets.IDescriptor
zombie.network.packets.NetTimedActionPacket
zombie.network.packets.ObjectChangePacket
zombie.network.packets.ObjectModDataPacket
zombie.network.packets.RemoveItemFromSquarePacket
zombie.network.packets.service.GlobalModDataPacket
zombie.network.packets.service.PlayerInventoryPacket
zombie.network.packets.service.ReceiveContainerModDataPacket
zombie.network.packets.service.ReceiveModDataPacket
zombie.network.packets.service.RequestUserLogPacket
zombie.network.packets.service.StatisticsPacket
zombie.network.packets.SyncHandWeaponFieldsPacket
zombie.network.packets.SyncItemFieldsPacket
zombie.network.packets.SyncItemModDataPacket
zombie.network.packets.SyncThumpablePacket
zombie.network.PZNetKahluaTableImpl
zombie.network.PZNetKahluaTableImpl$1
zombie.network.ServerSettings
zombie.network.SpawnRegions
zombie.network.statistics.data.Statistic
zombie.network.statistics.StatusManager
zombie.network.TableNetworkUtils
zombie.pathfind.nativeCode.PathfindNative
zombie.pathfind.PathFindBehavior2
zombie.pathfind.PolygonalMap2
zombie.popman.PoolCaps
zombie.popman.ZombiePopulationManager
zombie.radio.devices.DevicePresets
zombie.radio.RadioAPI
zombie.randomizedWorld.randomizedBuilding.RandomizedBuildingBase
zombie.randomizedWorld.randomizedBuilding.RBBasic
zombie.randomizedWorld.randomizedRanch.RanchZoneDefinitions
zombie.randomizedWorld.randomizedVehicleStory.RVSRegionalProfessionVehicle
zombie.randomizedWorld.RandomizedWorldBase
zombie.SandboxOptions
zombie.SandboxOptions$BooleanSandboxOption
zombie.SandboxOptions$DoubleSandboxOption
zombie.SandboxOptions$EnumSandboxOption
zombie.SandboxOptions$IntegerSandboxOption
zombie.SandboxOptions$SandboxOption
zombie.SandboxOptions$StringSandboxOption
zombie.savefile.SavefileThumbnail
zombie.scripting.entity.components.crafting.CraftRecipe
zombie.scripting.itemConfig.generators.GeneratorLuaFunc
zombie.scripting.logic.ItemCodeOnCreate
zombie.scripting.logic.RecipeCodeHelper
zombie.scripting.logic.RecipeCodeOnCreate
zombie.scripting.logic.RecipeCodeOnTest
zombie.scripting.objects.EvolvedRecipe
zombie.scripting.objects.Item
zombie.scripting.objects.VehicleScript
zombie.scripting.objects.VehicleScript$Part
zombie.scripting.ScriptManager
zombie.spnetwork.SinglePlayerClient
zombie.spnetwork.SinglePlayerServer
zombie.text.templating.ITemplateBuilder
zombie.text.templating.ReplaceProvider
zombie.text.templating.ReplaceProviderLua
zombie.text.templating.TemplateText
zombie.text.templating.TemplateTextBuilder
zombie.ui.AtomUI
zombie.ui.AtomUIMap
zombie.ui.AtomUIText
zombie.ui.AtomUITextEntry
zombie.ui.AtomUITexture
zombie.ui.DialogButton
zombie.ui.GenericButton
zombie.ui.ISUIWrapper.ISContextMenuWrapper
zombie.ui.ISUIWrapper.ISPanelWrapper
zombie.ui.ISUIWrapper.ISScrollBarWrapper
zombie.ui.ISUIWrapper.ISToolTipWrapper
zombie.ui.ISUIWrapper.ISUIElementWrapper
zombie.ui.ISUIWrapper.LuaHelpers
zombie.ui.RadialProgressBar
zombie.ui.UI3DModel
zombie.ui.UIDebugConsole
zombie.ui.UIElement
zombie.ui.UIManager
zombie.ui.UITextBox2
zombie.util.AdjacentFreeTileFinder
zombie.vehicles.BaseVehicle
zombie.vehicles.EditVehicleState
zombie.vehicles.EditVehicleState$LuaEnvironment
zombie.vehicles.UI3DScene
zombie.vehicles.UI3DScene$RotateGizmo
zombie.vehicles.UI3DScene$ScaleGizmo
zombie.vehicles.UI3DScene$TranslateGizmo
zombie.vehicles.VehiclePart
zombie.vehicles.VehiclePartOwner
zombie.vehicles.VehicleParts
zombie.vehicles.VehicleType
zombie.worldMap.editor.WorldMapEditorState
zombie.worldMap.MapDefinitions
zombie.worldMap.streets.WorldMapStreet
zombie.worldMap.symbols.WorldMapSymbolsV2
zombie.worldMap.symbols.WorldMapSymbolsV2$WorldMapBaseSymbolV2
zombie.worldMap.symbols.WorldMapSymbolsV2$WorldMapTextSymbolV2
zombie.worldMap.symbols.WorldMapSymbolsV2$WorldMapTextureSymbolV2
zombie.worldMap.UIWorldMap
zombie.world.moddata.GlobalModData
zombie.world.moddata.ModData
zombie.ZomboidGlobals

```
