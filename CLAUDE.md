# LoggerMinusMinus - Developer Notes

## Project Purpose

Minimal memory-footprint Burp Suite extension that streams HTTP traffic to CSV files. Created as an alternative to Logger++ which has memory leak issues (~500 MB for 10k requests).

**Goal**: <10 MB memory usage by streaming directly to disk with no in-memory storage.

## Critical Requirements

### MUST MAINTAIN LOGGER++ FORMAT COMPATIBILITY

**DO NOT modify CSV output format without explicit approval.**

Automated tools depend on exact Logger++ CSV format:
- Date format: `yyyy/MM/dd HH:mm:ss`
- Field headers: Must match `LogEntryField.java` enum (e.g., "Entry.Number", "Request.URL", etc.)
- Field order: Exact order defined in `LogEntryField` enum (56 fields total)
- CSV escaping: Uses Apache Commons Text `StringEscapeUtils.escapeCsv()`

**Reference file**: `CSVStreamWriter.java:getValueByField()` - contains all field extraction logic matching Logger++

## Architecture

### Core Components

1. **CSVStreamWriter.java** - Streams entries directly to CSV, no memory storage
2. **HttpRequestHandler.java** - Captures HTTP traffic from all Burp tools (except Proxy)
3. **ProxyHandler.java** - Handles Proxy-specific traffic (separate handler needed for proxy responses)
4. **ConfigPanel.java** - Swing UI for configuration
5. **LogEntryField.java** - Enum defining all 56 Logger++ fields

## Build Info

- **Java Version**: 17 (required by Montoya API)
- **Burp API**: Montoya API 2023.12.1
- **Dependencies**: Apache Commons Text 1.14.0 (CSV escaping)
- **Build Command**: `./gradlew clean build`
- **Output**: `build/libs/LoggerMinusMinus-1.0.0.jar`
