#define UNICODE
#define _UNICODE
#include <windows.h>
DWORD _tls_index=TLS_OUT_OF_INDEXES;
static void append(wchar_t *a,const wchar_t *b){while(*a)a++;while((*a++=*b++));}
void WINAPI wWinMainCRTStartup(void){
 wchar_t root[2048]={0},pointer[2200]={0},app[2400]={0},java[2600]={0},command[6000]={0},launcher[2048]={0};
 char version[100]={0};DWORD size=0;STARTUPINFOW si={0};PROCESS_INFORMATION pi={0};
 GetModuleFileNameW(NULL,root,2048);lstrcpyW(launcher,root);int n=lstrlenW(root);while(n>0&&root[n-1]!=L'\\')n--;root[n? n-1:0]=0;
 lstrcpyW(pointer,root);append(pointer,L"\\active-version.txt");HANDLE f=CreateFileW(pointer,GENERIC_READ,FILE_SHARE_READ,NULL,OPEN_EXISTING,0,NULL);
 if(f==INVALID_HANDLE_VALUE)goto fail;ReadFile(f,version,99,&size,NULL);CloseHandle(f);
 if(size<1||size>60)goto fail;for(DWORD i=0;i<size;i++)if((version[i]<'0'||version[i]>'9')&&version[i]!='.')goto fail;
 lstrcpyW(app,root);append(app,L"\\versions\\");n=lstrlenW(app);for(DWORD i=0;i<size;i++)app[n++]=(wchar_t)version[i];app[n]=0;
 lstrcpyW(java,app);append(java,L"\\jre8\\bin\\javaw.exe");
 SetEnvironmentVariableW(L"CODEWISE_LAUNCHER_PATH",launcher);SetEnvironmentVariableW(L"CODEWISE_PLUGIN_HOME",app);SetEnvironmentVariableW(L"CODEWISE_INSTALL_ROOT",root);SetEnvironmentVariableW(L"CODEWISE_UPDATE_MODE",L"installed");
 lstrcpyW(command,L"\"");append(command,java);append(command,L"\" -jar \"");append(command,app);append(command,L"\\ai-coding-client.jar\"");si.cb=sizeof(si);
 if(!CreateProcessW(java,command,NULL,NULL,FALSE,CREATE_NO_WINDOW,NULL,app,&si,&pi))goto fail;CloseHandle(pi.hThread);CloseHandle(pi.hProcess);ExitProcess(0);
 fail:MessageBoxW(NULL,L"程序文件缺失或安装不完整，请重新运行安装包。",L"东曜·灵犀",MB_OK|MB_ICONERROR);ExitProcess(1);
}
