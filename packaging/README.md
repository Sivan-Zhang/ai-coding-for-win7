# Windows exe Packaging

V1 recommends Launch4j because it can wrap a Java 8 Swing jar as a Windows exe while still allowing a bundled JRE.

## Build jar

```bat
mvn clean package
```

## Build exe with Maven

```bat
mvn -Pexe clean verify
```

This creates:

```text
target/ai-coding-client.exe
```

## Create exe with Launch4j

1. Install Launch4j on a packaging machine.
2. Run `package-dist.bat -BuildExe` from the project root.
3. Open `dist\launch4j.xml`.
4. Build wrapper.

Expected delivery folder:

```text
dist/
  ai-coding-client.exe
  ai-coding-client-1.1.3.jar
  config.properties
  run.bat
  launch4j.xml
  README.md
  ACCEPTANCE.md
  RELEASE_NOTES.md
  jre8/
  logs/
```

Before generating the exe, `dist\run.bat` can be used to launch the jar directly for smoke testing.

`jre8` should contain a Windows Java 8 runtime verified on Windows 7. If the customer environment already has Java 8 installed, `jre8` can be omitted, but bundling it is safer for internal rollout.

## Notes

- Keep `config.properties` outside the jar so the internal API URL and model name can be changed without rebuilding.
- Users can also update these values from the app's `Settings` button.
- Prefer HTTP inside the trusted internal network unless the Java 8 certificate store is prepared for the internal HTTPS certificate chain.
- The client never commits SVN changes and never runs system commands.
