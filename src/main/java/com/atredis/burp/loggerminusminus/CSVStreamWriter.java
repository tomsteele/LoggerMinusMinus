package com.slime.burp.loggerminusminus;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.message.HttpHeader;
import burp.api.montoya.http.message.params.ParsedHttpParameter;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;
import org.apache.commons.text.StringEscapeUtils;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * CSV writer that matches Logger++ CSV export format exactly
 */
public class CSVStreamWriter {

    private final MontoyaApi api;
    private final ConfigPanel configPanel;
    private BufferedWriter writer;
    // Use ThreadLocal for thread-safe date formatting
    private static final ThreadLocal<SimpleDateFormat> DATE_FORMAT =
        ThreadLocal.withInitial(() -> new SimpleDateFormat("yyyy/MM/dd HH:mm:ss"));
    private final Object writerLock = new Object();
    private volatile boolean headerWritten = false;
    private volatile int entryNumber = 0;

    public CSVStreamWriter(MontoyaApi api, ConfigPanel configPanel) {
        this.api = api;
        this.configPanel = configPanel;
    }

    private void ensureWriterOpen() throws IOException {
        synchronized (writerLock) {
            if (writer == null) {
                java.io.File csvFile = configPanel.getCSVFile();
                boolean fileExists = csvFile.exists() && csvFile.length() > 0;

                writer = new BufferedWriter(new FileWriter(csvFile, true));

                // Write header if file is new or empty
                if (!fileExists || !headerWritten) {
                    writer.write(buildCSVHeader());
                    writer.newLine();
                    writer.flush();
                    headerWritten = true;
                }

                configPanel.setStatus("Logging to " + csvFile.getName(), false);
            }
        }
    }

    public void writeEntry(HttpRequest request, HttpResponse response, Date requestTime, Date responseTime, String tool) {
        if (!configPanel.isEnabled()) {
            return;
        }

        try {
            ensureWriterOpen();

            String csvLine = buildCSVLine(request, response, requestTime, responseTime, tool);

            synchronized (writerLock) {
                writer.write(csvLine);
                writer.newLine();
                writer.flush(); // Flush immediately for streaming
                entryNumber++;
            }

        } catch (IOException e) {
            api.logging().logToError("Failed to write to CSV: " + e.getMessage());
            configPanel.setStatus("Error writing to CSV: " + e.getMessage(), true);
        }
    }

    /**
     * Build CSV header matching Logger++ format exactly
     */
    private String buildCSVHeader() {
        StringBuilder sb = new StringBuilder();
        LogEntryField[] fields = LogEntryField.values();

        for (int i = 0; i < fields.length; i++) {
            if (i > 0) sb.append(",");
            sb.append(fields[i].getFullLabel());
        }

        return sb.toString();
    }

    /**
     * Build CSV line matching Logger++ format exactly
     * Uses same logic as LogEntry.getValueByKey()
     */
    private String buildCSVLine(HttpRequest request, HttpResponse response, Date requestTime, Date responseTime, String tool) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;

        for (LogEntryField field : LogEntryField.values()) {
            if (!first) sb.append(",");
            first = false;

            Object value = getValueByField(field, request, response, requestTime, responseTime, tool);
            String stringValue = formatValue(value);
            sb.append(StringEscapeUtils.escapeCsv(sanitize(stringValue)));
        }

        return sb.toString();
    }

    /**
     * Get value for a field - matches LogEntry.getValueByKey() logic exactly
     */
    private Object getValueByField(LogEntryField field, HttpRequest request, HttpResponse response,
                                     Date requestTime, Date responseTime, String tool) {
        try {
            switch (field) {
                // Entry fields
                case NUMBER:
                    return entryNumber + 1;
                case PROXY_TOOL:
                case REQUEST_TOOL:
                    return tool;
                case TAGS:
                    return List.of(); // Empty list - no tags in minimal logger
                case INSCOPE:
                    return api.scope().isInScope(request.url());
                case LISTENER_INTERFACE:
                    return ""; // Not available in minimal logger
                case CLIENT_IP:
                    return ""; // Not available in minimal logger

                // Request fields
                case URL:
                    return request.url();
                case PATH:
                    return request.path();
                case QUERY:
                    String query = request.query();
                    return query != null ? query : "";
                case PATHQUERY:
                    String path = request.path();
                    String q = request.query();
                    return q != null ? path + "?" + q : path;
                case METHOD:
                    return request.method();
                case PROTOCOL:
                    return request.httpService().secure() ? "https" : "http";
                case ISSSL:
                    return request.httpService().secure();
                case HOSTNAME:
                    return request.httpService().host();
                case HOST:
                    String protocol = request.httpService().secure() ? "https" : "http";
                    int port = request.httpService().port();
                    boolean isDefaultPort = (protocol.equals("https") && port == 443) || (protocol.equals("http") && port == 80);
                    return protocol + "://" + request.httpService().host() + (isDefaultPort ? "" : ":" + port);
                case PORT:
                    return (short) request.httpService().port();
                case REQUEST_TIME:
                    return requestTime;
                case REQUEST_CONTENT_TYPE:
                    String ct = request.headerValue("Content-Type");
                    return ct != null ? ct : "";
                case REQUEST_HTTP_VERSION:
                    return request.httpVersion();
                case EXTENSION:
                    String p = request.path();
                    if (p.contains(".")) {
                        int lastSlash = p.lastIndexOf("/");
                        int lastDot = p.lastIndexOf(".");
                        if (lastDot > lastSlash) {
                            return p.substring(lastDot + 1);
                        }
                    }
                    return "";
                case REFERRER:
                    String ref = request.headerValue("Referer");
                    return ref != null ? ref : "";
                case HASPARAMS:
                    return request.hasParameters();
                case HASGETPARAM:
                    return request.query() != null && !request.query().isEmpty();
                case HASPOSTPARAM:
                    return request.body().length() > 0;
                case HASCOOKIEPARAM:
                    return request.hasHeader("Cookie");
                case PARAMETER_COUNT:
                    return request.parameters().size();
                case PARAMETERS:
                    return request.parameters().stream()
                            .filter(param -> param.type() != burp.api.montoya.http.message.params.HttpParameterType.COOKIE)
                            .map(ParsedHttpParameter::name)
                            .collect(Collectors.toList());
                case SENTCOOKIES:
                    String cookie = request.headerValue("Cookie");
                    return cookie != null ? cookie : "";
                case USES_COOKIE_JAR:
                    return "No"; // Not implemented in minimal logger
                case ORIGIN:
                    String origin = request.headerValue("Origin");
                    return origin != null ? origin : "";
                case REQUEST_LENGTH:
                    return request.toByteArray().length();
                case REQUEST_BODY_LENGTH:
                    return request.body().length();
                case REQUEST_HEADERS:
                    List<HttpHeader> reqHeaders = request.headers();
                    if (reqHeaders == null || reqHeaders.isEmpty()) return "";
                    return String.format("%s %s %s\r\n%s",
                            request.method(), request.path(), request.httpVersion(),
                            reqHeaders.stream().map(HttpHeader::toString).collect(Collectors.joining("\r\n")));
                case REQUEST_BODY:
                    return request.bodyToString();
                case BASE64_REQUEST:
                    return Base64.getEncoder().encodeToString(request.toByteArray().getBytes());
                case COMMENT:
                    return ""; // Not tracked in minimal logger
                case COMPLETE:
                    return response != null;

                // Response fields
                case STATUS:
                    return response != null ? response.statusCode() : (short) -1;
                case STATUS_TEXT:
                    return response != null ? response.reasonPhrase() : "";
                case RESPONSE_HTTP_VERSION:
                    return response != null ? response.httpVersion() : "";
                case RESPONSE_TIME:
                    return responseTime;
                case RTT:
                    if (requestTime != null && responseTime != null) {
                        return (int) (responseTime.getTime() - requestTime.getTime());
                    }
                    return -1;
                case RESPONSE_CONTENT_TYPE:
                    if (response != null) {
                        String respCt = response.headerValue("Content-Type");
                        return respCt != null ? respCt : "";
                    }
                    return "";
                case MIME_TYPE:
                    return response != null ? response.statedMimeType() : "";
                case INFERRED_TYPE:
                    return response != null ? response.inferredMimeType() : "";
                case TITLE:
                    if (response != null && response.inferredMimeType() == burp.api.montoya.http.message.MimeType.HTML) {
                        String body = response.bodyToString();
                        if (body.contains("<title>")) {
                            int start = body.indexOf("<title>") + 7;
                            int end = body.indexOf("</title>", start);
                            if (end > start) {
                                return body.substring(start, end).trim();
                            }
                        }
                    }
                    return "";
                case HAS_SET_COOKIES:
                    return response != null && response.hasHeader("Set-Cookie");
                case NEW_COOKIES:
                    if (response != null) {
                        return response.cookies().stream()
                                .map(c -> c.name() + "=" + c.value())
                                .collect(Collectors.toList());
                    }
                    return List.of();
                case RESPONSE_LENGTH:
                    return response != null ? response.toByteArray().length() : -1;
                case RESPONSE_BODY_LENGTH:
                    return response != null ? response.body().length() : -1;
                case REDIRECT_URL:
                    if (response != null) {
                        String loc = response.headerValue("Location");
                        return loc != null ? loc : "";
                    }
                    return "";
                case RESPONSE_HEADERS:
                    if (response != null) {
                        List<HttpHeader> respHeaders = response.headers();
                        if (respHeaders != null && !respHeaders.isEmpty()) {
                            return respHeaders.stream().map(HttpHeader::toString).collect(Collectors.joining("\r\n"));
                        }
                    }
                    return "";
                case RESPONSE_BODY:
                    return response != null ? response.bodyToString() : "";
                case BASE64_RESPONSE:
                    return response != null ? Base64.getEncoder().encodeToString(response.toByteArray().getBytes()) : "";
                case RESPONSE_HASH:
                    if (response != null) {
                        try {
                            MessageDigest md = MessageDigest.getInstance("SHA-1");
                            byte[] hash = md.digest(response.bodyToString().getBytes());
                            StringBuilder hexString = new StringBuilder();
                            for (byte b : hash) {
                                String hex = Integer.toHexString(0xff & b);
                                if (hex.length() == 1) hexString.append('0');
                                hexString.append(hex);
                            }
                            return hexString.toString();
                        } catch (Exception e) {
                            return "";
                        }
                    }
                    return "";
                case REFLECTED_PARAMS:
                    return List.of(); // Not implemented in minimal logger
                case REFLECTION_COUNT:
                    return 0; // Not implemented in minimal logger

                default:
                    return "";
            }
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * Format value to string - matches Logger++ formatting
     */
    private String formatValue(Object value) {
        if (value == null) {
            return "";
        }

        // Date formatting - use Logger++ format (thread-safe)
        if (value instanceof Date) {
            return DATE_FORMAT.get().format((Date) value);
        }

        // Use String.valueOf() like Logger++ does
        return String.valueOf(value);
    }

    /**
     * Sanitize string to prevent CSV injection - matches Logger++ exactly
     */
    private static String sanitize(String string) {
        if (string == null) return "";
        if (string.isEmpty()) return "";

        char first = string.charAt(0);
        return switch (first) {
            case '=', '-', '+', '@' -> "'" + string;
            default -> string;
        };
    }

    /**
     * Called when the CSV file path changes - closes current file and prepares for new one
     */
    public void onFileChanged() {
        synchronized (writerLock) {
            // Close existing writer
            if (writer != null) {
                try {
                    writer.close();
                    api.logging().logToOutput("CSV file closed due to file change");
                } catch (IOException e) {
                    api.logging().logToError("Error closing CSV file: " + e.getMessage());
                }
                writer = null;
            }

            // Reset state for new file
            headerWritten = false;
            entryNumber = 0;

            api.logging().logToOutput("Ready to write to new CSV file");
        }
    }

    public void close() {
        synchronized (writerLock) {
            if (writer != null) {
                try {
                    writer.close();
                    api.logging().logToOutput("CSV file closed");
                } catch (IOException e) {
                    api.logging().logToError("Error closing CSV file: " + e.getMessage());
                }
                writer = null;
                headerWritten = false;
            }
        }
    }
}
