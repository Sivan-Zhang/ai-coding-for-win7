using System;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Reflection;
using System.Windows.Forms;

internal static class SingleExeLauncher
{
    private const string ApplicationName = "AI Coding for Win7";
    // Keep the Java 8 Win7 payload separate from the earlier Java 17 cache.
    private const string Version = "1.1.3-win7-java8";
    private const string PayloadResourceName = "payload.zip";

    [STAThread]
    private static void Main()
    {
        try
        {
            string appRoot = Environment.GetEnvironmentVariable("AI_CODING_INSTALL_DIR");
            if (String.IsNullOrWhiteSpace(appRoot))
            {
                appRoot = Path.Combine(
                    Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                    ApplicationName);
            }
            string appDirectory = Path.Combine(appRoot, Version);
            string appExecutable = Path.Combine(appDirectory, "ai-coding-for-win7.exe");

            if (!File.Exists(appExecutable))
            {
                ExtractApplication(appRoot, appDirectory);
            }

            Process.Start(new ProcessStartInfo(appExecutable) { UseShellExecute = true });
        }
        catch (Exception exception)
        {
            string logPath = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                ApplicationName,
                "launcher-error.log");
            try
            {
                Directory.CreateDirectory(Path.GetDirectoryName(logPath));
                File.WriteAllText(logPath, exception.ToString());
            }
            catch
            {
                // Keep the original startup error visible even if the log cannot be written.
            }

            MessageBox.Show(
                "AI Coding for Win7 could not start.\r\n\r\n" + exception.Message,
                ApplicationName,
                MessageBoxButtons.OK,
                MessageBoxIcon.Error);
        }
    }

    private static void ExtractApplication(string appRoot, string appDirectory)
    {
        Directory.CreateDirectory(appRoot);
        string extractionDirectory = Path.Combine(
            appRoot,
            Version + ".extracting-" + Guid.NewGuid().ToString("N"));

        try
        {
            Directory.CreateDirectory(extractionDirectory);
            string archivePath = Path.Combine(extractionDirectory, "payload.zip");

            using (Stream payload = Assembly.GetExecutingAssembly()
                       .GetManifestResourceStream(PayloadResourceName))
            {
                if (payload == null)
                {
                    throw new InvalidOperationException("The embedded application payload is missing.");
                }

                using (FileStream archive = File.Create(archivePath))
                {
                    payload.CopyTo(archive);
                }
            }

            ZipFile.ExtractToDirectory(archivePath, extractionDirectory);
            File.Delete(archivePath);

            if (Directory.Exists(appDirectory))
            {
                Directory.Delete(appDirectory, true);
            }
            Directory.Move(extractionDirectory, appDirectory);
        }
        finally
        {
            if (Directory.Exists(extractionDirectory))
            {
                Directory.Delete(extractionDirectory, true);
            }
        }
    }
}
