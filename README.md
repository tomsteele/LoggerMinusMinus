# Logger--

A minimal memory-footprint Burp Suite extension that streams HTTP traffic directly to CSV files.

## Overview

Logger-- is designed to log HTTP traffic with minimal memory usage by streaming requests and responses directly to disk instead of storing them in memory. It produces CSV output compatible with Burp Suite's Logger++ extension format.

![screenshot](images/screenshot.png)

## Features

- **Low Memory Footprint**: Streams traffic directly to CSV files without storing entries in memory
- **Scope Filtering**: Option to log only in-scope items
- **Logger++ Compatible**: CSV output format matches Logger++ for compatibility with existing tools
- **Multi-Tool Support**: Captures traffic from all Burp Suite tools (Proxy, Scanner, Intruder, Repeater, etc.)
- **Real-time Logging**: Entries are written immediately as responses are received

## Requirements

- Burp Suite Professional
- Java 17 or higher

## Building

Things go easy if you build with Intellij and Java SDK 21. It will figure out all the Gradle stuff for you and just use the `jar` build step.

You can also just use Gradle:

```bash
./gradlew clean build
```

The compiled extension will be located at `build/libs/LoggerMinusMinus-1.0.0.jar`.

## Installation

1. Build the extension or download the JAR file
2. In Burp Suite, go to **Extensions** ? **Installed** ? **Add**
3. Select the JAR file (`LoggerMinusMinus-1.0.0.jar`)
4. The extension will appear as "Logger--" in the extensions list

## Usage

1. Navigate to the **Logger--** tab in Burp Suite
2. Configure your CSV output file location (defaults to `~/LoggerMinusMinus.csv`)
3. Enable/disable logging using the "Enable Logging" checkbox
4. Optionally enable "Log In-Scope Items Only" to filter traffic
5. Use the "New File" button to start logging to a fresh file

## CSV Format

The CSV output includes all standard Logger++ fields:

- Request/Response metadata (timestamp, tool, URL, status code, etc.)
- Request details (method, headers, parameters, body, etc.)
- Response details (headers, body, MIME type, length, etc.)
- Timing information
