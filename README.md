# AI Coding for Win7

A Java 8 desktop AI coding assistant designed for Windows 7 x64 and newer Windows systems. It works with OpenAI-compatible `chat/completions` services and provides a local review-and-apply workflow for code changes.

## What it does

- Opens a local project, filters generated files, and lets the agent inspect files through controlled tools.
- Supports chat, code modification, and multi-step agent workflows with streamed output and tool traces.
- Shows file diffs before any write; confirmed writes are backed up locally first.
- Preserves common Windows text encodings, including UTF-8, UTF-8 BOM, and GBK.
- Includes an optional database workspace with schema browsing, read-only SQL queries, result preview, and CSV/Markdown export.
- Requires explicit confirmation for database writes and DDL operations.

## Requirements

- JDK 8
- Maven 3.8 or newer
- An OpenAI-compatible model endpoint

## Run locally

1. Copy `config.example.properties` to `config.properties` and fill in your own model endpoint and credentials. Do not commit this file.
2. Run `mvn clean package`.
3. Run `run.bat`. It keeps the command window open if Java or the application reports an error.

The project distributes a JAR only; it does not build or publish an EXE. If the app does not open, first run `java -version` and confirm that `target\\ai-coding-for-win7-1.1.3.jar` exists after the Maven build.

Runtime data is stored locally in `%USERPROFILE%\\.ai-coding-for-win7\\`, including configuration, conversation history, backups, exports, and logs.

## Security and publishing notes

- This repository intentionally excludes API keys, database credentials, user conversations, audit logs, release binaries, JDBC driver JARs, bundled JREs, and customer-specific brand assets.
- Use a read-only database account whenever possible. The database workspace validates read-only queries locally; write operations still require user confirmation.
- Review third-party dependency licenses and select a license for this repository before publishing it as open source.
