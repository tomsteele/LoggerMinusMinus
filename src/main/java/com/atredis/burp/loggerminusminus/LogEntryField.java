package com.slime.burp.loggerminusminus;

/**
 * Enum representing all LogEntryFields from Logger++
 * This ensures exact parity with Logger++ CSV exports
 */
public enum LogEntryField {
    // Entry fields
    NUMBER("Entry", "Number"),
    PROXY_TOOL("Entry", "Tool"),
    TAGS("Entry", "Tags"),
    INSCOPE("Entry", "InScope"),
    LISTENER_INTERFACE("Entry", "ListenInterface"),
    CLIENT_IP("Entry", "ClientIP"),

    // Request fields
    BASE64_REQUEST("Request", "AsBase64"),
    REQUEST_HEADERS("Request", "Headers"),
    REQUEST_BODY("Request", "Body"),
    REQUEST_BODY_LENGTH("Request", "BodyLength"),
    REQUEST_TIME("Request", "Time"),
    REQUEST_LENGTH("Request", "Length"),
    REQUEST_TOOL("Request", "Tool"),
    COMMENT("Request", "Comment"),
    COMPLETE("Request", "Complete"),
    URL("Request", "URL"),
    METHOD("Request", "Method"),
    PATH("Request", "Path"),
    QUERY("Request", "Query"),
    PATHQUERY("Request", "PathQuery"),
    PROTOCOL("Request", "Protocol"),
    ISSSL("Request", "IsSSL"),
    USES_COOKIE_JAR("Request", "UsesCookieJar"),
    HOSTNAME("Request", "Hostname"),
    HOST("Request", "Host"),
    PORT("Request", "Port"),
    REQUEST_CONTENT_TYPE("Request", "ContentType"),
    REQUEST_HTTP_VERSION("Request", "RequestHttpVersion"),
    EXTENSION("Request", "Extension"),
    REFERRER("Request", "Referrer"),
    HASPARAMS("Request", "HasParams"),
    HASGETPARAM("Request", "HasGetParam"),
    HASPOSTPARAM("Request", "HasPostParam"),
    HASCOOKIEPARAM("Request", "HasSentCookies"),
    SENTCOOKIES("Request", "SentCookies"),
    PARAMETER_COUNT("Request", "ParameterCount"),
    PARAMETERS("Request", "Parameters"),
    ORIGIN("Request", "Origin"),

    // Response fields
    BASE64_RESPONSE("Response", "AsBase64"),
    RESPONSE_HEADERS("Response", "Headers"),
    RESPONSE_BODY("Response", "Body"),
    RESPONSE_BODY_LENGTH("Response", "BodyLength"),
    RESPONSE_HASH("Response", "hash"),
    RESPONSE_TIME("Response", "Time"),
    RESPONSE_LENGTH("Response", "Length"),
    REDIRECT_URL("Response", "RedirectURL"),
    STATUS("Response", "Status"),
    STATUS_TEXT("Response", "StatusText"),
    RESPONSE_HTTP_VERSION("Response", "ResponseHttpVersion"),
    RTT("Response", "RTT"),
    TITLE("Response", "Title"),
    RESPONSE_CONTENT_TYPE("Response", "ContentType"),
    INFERRED_TYPE("Response", "InferredType"),
    MIME_TYPE("Response", "MimeType"),
    HAS_SET_COOKIES("Response", "HasSetCookies"),
    NEW_COOKIES("Response", "NewCookies"),
    REFLECTED_PARAMS("Response", "ReflectedParams"),
    REFLECTION_COUNT("Response", "ReflectionCount");

    private final String fieldGroup;
    private final String fieldName;

    LogEntryField(String fieldGroup, String fieldName) {
        this.fieldGroup = fieldGroup;
        this.fieldName = fieldName;
    }

    public String getFullLabel() {
        return fieldGroup + "." + fieldName;
    }
}
