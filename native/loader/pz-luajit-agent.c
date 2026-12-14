/* pz-luajit-agent.dll: Windows loader for pz-luajit.jar, used as the FIRST vmArgs entry
 *   -agentpath:<game>\pz-luajit-agent.dll=<game>\pz-luajit.jar
 *
 * Why: ProjectZomboid64.exe sits in the game root, not in jre64\bin. A plain -javaagent placed
 * ahead of ZombieBuddy makes the JVM load jre64\bin\instrument.dll before java.dll/jli.dll are in
 * memory, and Windows looks for those two next to the .exe: the load fails, and copying them into
 * the game root loads java.dll twice ("platform encoding not initialized" in ZombieBuddy).
 * This loader loads instrument.dll with LOAD_WITH_ALTERED_SEARCH_PATH so its imports resolve from
 * jre64\bin (one java.dll, the one the JVM uses), then hands the options (the jar path) to
 * instrument's Agent_OnLoad: the same as -javaagent:<jar>, just loaded correctly.
 *
 * Build: x86_64-w64-mingw32-gcc -O2 -shared -s -o pz-luajit-agent.dll pz-luajit-agent.c
 */
#include <windows.h>
#include <stdio.h>
#include <wchar.h>

typedef int (*agent_onload)(void *vm, char *options, void *reserved);

static int skip(const char *why) {
    /* Never block the game: without the agent it simply runs stock Kahlua. */
    fprintf(stderr, "[pz-luajit-agent] %s, game runs stock\n", why);
    return 0;
}

__declspec(dllexport) int Agent_OnLoad(void *vm, char *options, void *reserved) {
    wchar_t path[MAX_PATH + 32];
    HMODULE jvm = GetModuleHandleW(L"jvm.dll");
    DWORD n = jvm ? GetModuleFileNameW(jvm, path, MAX_PATH) : 0;
    if (n == 0 || n >= MAX_PATH) return skip("jvm.dll not found");
    for (int k = 0; k < 2; k++) {               /* ...\jre64\bin\server\jvm.dll -> ...\jre64\bin */
        wchar_t *s = wcsrchr(path, L'\\');
        if (!s) return skip("unexpected jvm.dll path");
        *s = 0;
    }
    wcscat(path, L"\\instrument.dll");
    HMODULE inst = LoadLibraryExW(path, NULL, LOAD_WITH_ALTERED_SEARCH_PATH);
    if (!inst) return skip("instrument.dll failed to load");
    agent_onload f = (agent_onload)GetProcAddress(inst, "Agent_OnLoad");
    if (!f) return skip("instrument.dll has no Agent_OnLoad");
    return f(vm, options, reserved);
}
