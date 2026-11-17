#include <windows.h>
DWORD _tls_index = TLS_OUT_OF_INDEXES;
void WINAPI wWinMainCRTStartup(void) {
 wchar_t path[32768];
 if(GetEnvironmentVariableW(L"CODEWISE_UPDATE_READY",path,32768)) {
  HANDLE file=CreateFileW(path,GENERIC_WRITE,0,0,CREATE_ALWAYS,FILE_ATTRIBUTE_NORMAL,0);
  if(file!=INVALID_HANDLE_VALUE){DWORD written;WriteFile(file,"12345",5,&written,0);CloseHandle(file);}
 }
 ExitProcess(0);
}
