#define UNICODE
#define _UNICODE

#include <windows.h>

#pragma pack(push, 1)
typedef struct PayloadFooter {
    char magic[8];
    unsigned long long unpackerSize;
    unsigned long long archiveSize;
} PayloadFooter;
#pragma pack(pop)

static const char FOOTER_MAGIC[8] = {'A', 'I', 'C', 'P', 'A', 'Y', '1', 0};
DWORD _tls_index = TLS_OUT_OF_INDEXES;

static void zeroBytes(void *value, SIZE_T size) {
    BYTE *bytes = (BYTE *) value;
    while (size-- > 0) {
        *bytes++ = 0;
    }
}

static int bytesEqual(const char *left, const char *right, SIZE_T size) {
    while (size-- > 0) {
        if (*left++ != *right++) {
            return 0;
        }
    }
    return 1;
}

static int copyWide(wchar_t *destination, SIZE_T capacity, const wchar_t *source) {
    SIZE_T index = 0;
    if (capacity == 0) {
        return 0;
    }
    while (source[index] != 0) {
        if (index + 1 >= capacity) {
            destination[0] = 0;
            return 0;
        }
        destination[index] = source[index];
        index++;
    }
    destination[index] = 0;
    return 1;
}

static int appendWide(wchar_t *destination, SIZE_T capacity, const wchar_t *source) {
    SIZE_T index = 0;
    while (index < capacity && destination[index] != 0) {
        index++;
    }
    if (index == capacity) {
        return 0;
    }
    while (*source != 0) {
        if (index + 1 >= capacity) {
            return 0;
        }
        destination[index++] = *source++;
    }
    destination[index] = 0;
    return 1;
}

static int makePath(wchar_t *destination, SIZE_T capacity, const wchar_t *base, const wchar_t *suffix) {
    return copyWide(destination, capacity, base) && appendWide(destination, capacity, suffix);
}

/* Avoid sharing a stale extracted JAR after an EXE is replaced in place. */
static int appendHex64(wchar_t *destination, SIZE_T capacity, unsigned long long value) {
    static const wchar_t digits[] = L"0123456789abcdef";
    wchar_t text[17];
    int index = 16;
    text[index] = 0;
    do {
        text[--index] = digits[value & 0x0f];
        value >>= 4;
    } while (value != 0 && index > 0);
    return appendWide(destination, capacity, &text[index]);
}

static void showError(const wchar_t *message) {
    MessageBoxW(NULL, message, L"DongAn CodeWise", MB_OK | MB_ICONERROR);
}

static int copySegment(HANDLE source, unsigned long long offset, unsigned long long length,
                       const wchar_t *target) {
    HANDLE output;
    LARGE_INTEGER position;
    BYTE buffer[65536];
    DWORD readCount;
    DWORD writeCount;

    position.QuadPart = (LONGLONG) offset;
    if (!SetFilePointerEx(source, position, NULL, FILE_BEGIN)) {
        return 0;
    }
    output = CreateFileW(target, GENERIC_WRITE, 0, NULL, CREATE_ALWAYS, FILE_ATTRIBUTE_NORMAL, NULL);
    if (output == INVALID_HANDLE_VALUE) {
        return 0;
    }
    while (length > 0) {
        DWORD chunk = length > sizeof(buffer) ? (DWORD) sizeof(buffer) : (DWORD) length;
        if (!ReadFile(source, buffer, chunk, &readCount, NULL) || readCount != chunk
                || !WriteFile(output, buffer, chunk, &writeCount, NULL) || writeCount != chunk) {
            CloseHandle(output);
            return 0;
        }
        length -= chunk;
    }
    CloseHandle(output);
    return 1;
}

static int runHidden(const wchar_t *command, const wchar_t *workingDirectory) {
    STARTUPINFOW startup;
    PROCESS_INFORMATION process;
    wchar_t mutableCommand[8192];
    DWORD exitCode = 1;

    zeroBytes(&startup, sizeof(startup));
    zeroBytes(&process, sizeof(process));
    startup.cb = sizeof(startup);
    startup.dwFlags = STARTF_USESHOWWINDOW;
    startup.wShowWindow = SW_HIDE;
    if (!copyWide(mutableCommand, sizeof(mutableCommand) / sizeof(wchar_t), command)
            || !CreateProcessW(NULL, mutableCommand, NULL, NULL, FALSE, CREATE_NO_WINDOW,
            NULL, workingDirectory, &startup, &process)) {
        return 0;
    }
    WaitForSingleObject(process.hProcess, INFINITE);
    GetExitCodeProcess(process.hProcess, &exitCode);
    CloseHandle(process.hThread);
    CloseHandle(process.hProcess);
    return exitCode == 0;
}

static int applicationMain(void) {
    wchar_t selfPath[MAX_PATH];
    wchar_t pluginHome[MAX_PATH];
    wchar_t tempPath[MAX_PATH];
    wchar_t basePath[MAX_PATH];
    wchar_t appPath[MAX_PATH];
    wchar_t unpackerPath[MAX_PATH];
    wchar_t archivePath[MAX_PATH];
    wchar_t javawPath[MAX_PATH];
    wchar_t jarPath[MAX_PATH];
    wchar_t extractCommand[8192];
    wchar_t launchCommand[8192];
    HANDLE source;
    LARGE_INTEGER fileSize;
    LARGE_INTEGER footerPosition;
    PayloadFooter footer;
    DWORD footerRead;
    unsigned long long dataOffset;
    STARTUPINFOW startup;
    PROCESS_INFORMATION process;
    WIN32_FILE_ATTRIBUTE_DATA selfAttributes;
    unsigned long long cacheKey;

    if (GetModuleFileNameW(NULL, selfPath, MAX_PATH) == 0
            || GetTempPathW(MAX_PATH, tempPath) == 0
            || !GetFileAttributesExW(selfPath, GetFileExInfoStandard, &selfAttributes)) {
        showError(L"Unable to prepare the portable application launcher.");
        return 1;
    }
    cacheKey = ((unsigned long long) selfAttributes.ftLastWriteTime.dwHighDateTime << 32)
            | selfAttributes.ftLastWriteTime.dwLowDateTime;
    /* Optional renderer lives beside the user's EXE, outside the temporary app cache. */
    SetEnvironmentVariableW(L"CODEWISE_LAUNCHER_PATH", selfPath);
    if (copyWide(pluginHome, MAX_PATH, selfPath)) {
        SIZE_T end = 0;
        while (pluginHome[end]) { end++; }
        while (end > 0 && pluginHome[end - 1] != L'\\') { end--; }
        if (end > 0) {
            pluginHome[end - 1] = 0;
            SetEnvironmentVariableW(L"CODEWISE_PLUGIN_HOME", pluginHome);
        }
    }
    if (!copyWide(basePath, MAX_PATH, tempPath)
            || !appendWide(basePath, MAX_PATH, L"DongAn-CodeWise-Portable-")
            || !appendHex64(basePath, MAX_PATH, cacheKey)
            || !makePath(appPath, MAX_PATH, basePath, L"\\app")
            || !makePath(unpackerPath, MAX_PATH, basePath, L"\\unpacker.exe")
            || !makePath(archivePath, MAX_PATH, basePath, L"\\payload.7z")
            || !makePath(javawPath, MAX_PATH, appPath, L"\\jre8\\bin\\javaw.exe")
            || !makePath(jarPath, MAX_PATH, appPath, L"\\ai-coding-client.jar")) {
        showError(L"Unable to prepare the portable application launcher.");
        return 1;
    }
    CreateDirectoryW(basePath, NULL);
    CreateDirectoryW(appPath, NULL);

    source = CreateFileW(selfPath, GENERIC_READ, FILE_SHARE_READ, NULL, OPEN_EXISTING,
            FILE_ATTRIBUTE_NORMAL, NULL);
    if (source == INVALID_HANDLE_VALUE || !GetFileSizeEx(source, &fileSize)
            || fileSize.QuadPart < (LONGLONG) sizeof(PayloadFooter)) {
        if (source != INVALID_HANDLE_VALUE) {
            CloseHandle(source);
        }
        showError(L"The portable application payload is invalid.");
        return 1;
    }
    footerPosition.QuadPart = fileSize.QuadPart - (LONGLONG) sizeof(PayloadFooter);
    if (!SetFilePointerEx(source, footerPosition, NULL, FILE_BEGIN)
            || !ReadFile(source, &footer, sizeof(footer), &footerRead, NULL)
            || footerRead != sizeof(footer) || !bytesEqual(footer.magic, FOOTER_MAGIC, sizeof(FOOTER_MAGIC))
            || footer.unpackerSize == 0 || footer.archiveSize == 0
            || footer.unpackerSize + footer.archiveSize + sizeof(PayloadFooter) > (unsigned long long) fileSize.QuadPart) {
        CloseHandle(source);
        showError(L"The portable application payload could not be verified.");
        return 1;
    }
    dataOffset = (unsigned long long) fileSize.QuadPart - footer.unpackerSize - footer.archiveSize
            - sizeof(PayloadFooter);
    if (!copySegment(source, dataOffset, footer.unpackerSize, unpackerPath)
            || !copySegment(source, dataOffset + footer.unpackerSize, footer.archiveSize, archivePath)) {
        CloseHandle(source);
        showError(L"The portable application files could not be extracted.");
        return 1;
    }
    CloseHandle(source);

    if (!copyWide(extractCommand, sizeof(extractCommand) / sizeof(wchar_t), L"\"")
            || !appendWide(extractCommand, sizeof(extractCommand) / sizeof(wchar_t), unpackerPath)
            || !appendWide(extractCommand, sizeof(extractCommand) / sizeof(wchar_t), L"\" x \"")
            || !appendWide(extractCommand, sizeof(extractCommand) / sizeof(wchar_t), archivePath)
            || !appendWide(extractCommand, sizeof(extractCommand) / sizeof(wchar_t), L"\" -o\"")
            || !appendWide(extractCommand, sizeof(extractCommand) / sizeof(wchar_t), appPath)
            || !appendWide(extractCommand, sizeof(extractCommand) / sizeof(wchar_t), L"\" -y")
            || !runHidden(extractCommand, basePath)) {
        showError(L"The portable application payload could not be unpacked.");
        return 1;
    }
    if (GetFileAttributesW(javawPath) == INVALID_FILE_ATTRIBUTES
            || GetFileAttributesW(jarPath) == INVALID_FILE_ATTRIBUTES) {
        showError(L"The bundled Java runtime or application JAR was not found after unpacking.");
        return 1;
    }

    zeroBytes(&startup, sizeof(startup));
    zeroBytes(&process, sizeof(process));
    startup.cb = sizeof(startup);
    startup.dwFlags = STARTF_USESHOWWINDOW;
    startup.wShowWindow = SW_HIDE;
    if (!copyWide(launchCommand, sizeof(launchCommand) / sizeof(wchar_t), L"\"")
            || !appendWide(launchCommand, sizeof(launchCommand) / sizeof(wchar_t), javawPath)
            || !appendWide(launchCommand, sizeof(launchCommand) / sizeof(wchar_t), L"\" -jar \"")
            || !appendWide(launchCommand, sizeof(launchCommand) / sizeof(wchar_t), jarPath)
            || !appendWide(launchCommand, sizeof(launchCommand) / sizeof(wchar_t), L"\"")
            || !CreateProcessW(javawPath, launchCommand, NULL, NULL, FALSE, 0,
            NULL, appPath, &startup, &process)) {
        showError(L"DongAn CodeWise could not be started.");
        return 1;
    }
    CloseHandle(process.hThread);
    CloseHandle(process.hProcess);
    return 0;
}

static void exitApplication(void) {
    ExitProcess((UINT) applicationMain());
}

void WINAPI mainCRTStartup(void) {
    exitApplication();
}

void WINAPI WinMainCRTStartup(void) {
    exitApplication();
}

void WINAPI wWinMainCRTStartup(void) {
    exitApplication();
}
