using System;
using System.IO;
using System.Runtime.InteropServices;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

// Separate process keeps browser lifetime and COM apartments independent of Swing.
class OfficeWebHost : Form {
    [DllImport("user32.dll")] static extern IntPtr SetParent(IntPtr child, IntPtr parent);
    [DllImport("user32.dll")] static extern bool GetClientRect(IntPtr window, out Rect rect);
    [DllImport("user32.dll")] static extern bool IsWindow(IntPtr window);
    [DllImport("user32.dll")] static extern bool IsWindowVisible(IntPtr window);
    [DllImport("user32.dll")] static extern bool IsWindowEnabled(IntPtr window);
    [DllImport("user32.dll")] static extern bool IsIconic(IntPtr window);
    [DllImport("user32.dll")] static extern IntPtr GetAncestor(IntPtr window,int flags);
    [DllImport("user32.dll")] static extern bool ClientToScreen(IntPtr window,ref Point point);
    [DllImport("user32.dll",EntryPoint="SetWindowLongPtrW")] static extern IntPtr SetOwner(IntPtr window,int index,IntPtr value);
    [DllImport("user32.dll")] static extern bool ShowWindow(IntPtr window,int command);
    [StructLayout(LayoutKind.Sequential)] struct Point {public int X,Y;}
    [DllImport("user32.dll")] static extern int GetWindowLong(IntPtr window,int index);
    [DllImport("user32.dll")] static extern int SetWindowLong(IntPtr window,int index,int value);
    [StructLayout(LayoutKind.Sequential)] struct Rect { public int Left, Top, Right, Bottom; }
    readonly WebView2 view = new WebView2();
    readonly IntPtr parent;
    readonly string url;
    readonly Timer timer = new Timer();
    static string profile;
    protected override bool ShowWithoutActivation { get { return parent!=IntPtr.Zero; } }
    OfficeWebHost(string address, IntPtr handle) {
        url=address; parent=handle; Text="智码 · 在线文档"; Width=1200; Height=850;
        if(parent!=IntPtr.Zero) FormBorderStyle=FormBorderStyle.None;
        view.Dock=DockStyle.Fill; Controls.Add(view);
        Load+=async (s,e)=> {
            try {
                // An owned borderless overlay avoids SetParent's cross-process input-queue
                // attachment, which can prevent Swing from regaining keyboard focus.
                if(parent!=IntPtr.Zero) SetOwner(Handle,-8,GetAncestor(parent,2));
                profile=Path.Combine(Path.GetTempPath(),"CodeWiseWebView",System.Diagnostics.Process.GetCurrentProcess().Id+"-"+Guid.NewGuid().ToString("N"));
                var environment=await CoreWebView2Environment.CreateAsync(null,profile);
                await view.EnsureCoreWebView2Async(environment);
                view.CoreWebView2.Settings.AreDevToolsEnabled=false;
                view.CoreWebView2.Settings.IsStatusBarEnabled=false;
                view.Source=new Uri(url);
                timer.Interval=150; timer.Tick+=(a,b)=> {
                    if(parent==IntPtr.Zero)return;
                    if(!IsWindow(parent)){Close();return;}
                    IntPtr owner=GetAncestor(parent,2);
                    if(!IsWindowVisible(parent)||IsIconic(owner)||!IsWindowEnabled(owner)){if(Visible)Hide();return;}
                    Rect r;Point point=new Point();if(GetClientRect(parent,out r)&&ClientToScreen(parent,ref point)){SetBounds(point.X,point.Y,r.Right,r.Bottom);if(!Visible)ShowWindow(Handle,8);}
                }; timer.Start(); Console.WriteLine("READY"); Console.Out.Flush();
            } catch(Exception ex) { Console.WriteLine("ERROR "+ex.Message); Console.Out.Flush(); Close(); }
        };
        FormClosed+=(s,e)=>{timer.Dispose();view.Dispose();};
    }
    [STAThread] static void Main(string[] args) {
        try {
            Console.OutputEncoding=System.Text.Encoding.UTF8;
            if(args.Length<1)throw new ArgumentException("URL required");
            var uri=new Uri(args[0]); if(uri.Scheme!="http"&&uri.Scheme!="https")throw new ArgumentException("HTTP required");
            Application.EnableVisualStyles(); Application.Run(new OfficeWebHost(args[0],args.Length>1?new IntPtr(long.Parse(args[1])):IntPtr.Zero));
            if(profile!=null && Path.GetDirectoryName(profile)==Path.Combine(Path.GetTempPath(),"CodeWiseWebView"))for(int i=0;i<5;i++){try{Directory.Delete(profile,true);break;}catch{System.Threading.Thread.Sleep(200);}}
        } catch(Exception ex){Console.WriteLine("ERROR "+ex.Message);}
    }
}
