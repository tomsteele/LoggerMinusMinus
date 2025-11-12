package com.slime.burp.loggerminusminus;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.core.ToolType;
import burp.api.montoya.http.handler.*;
import burp.api.montoya.http.message.requests.HttpRequest;

import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class HttpRequestHandler implements HttpHandler {

    private final MontoyaApi api;
    private final CSVStreamWriter csvWriter;
    private final ConfigPanel configPanel;

    // Store request times keyed by request hashcode
    private final Map<Integer, RequestData> pendingRequests = new ConcurrentHashMap<>();
    private final ScheduledExecutorService cleanupExecutor;

    private record RequestData(HttpRequest request, Date requestTime, String tool) {
    }

    public HttpRequestHandler(MontoyaApi api, CSVStreamWriter csvWriter, ConfigPanel configPanel) {
        this.api = api;
        this.csvWriter = csvWriter;
        this.configPanel = configPanel;

        // Start periodic cleanup task to prevent memory leaks from abandoned requests
        this.cleanupExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "LoggerMinusMinus-HttpCleanup");
            t.setDaemon(true);
            return t;
        });

        cleanupExecutor.scheduleAtFixedRate(
            this::cleanupAbandonedRequests,
            60, // initial delay
            60, // period
            TimeUnit.SECONDS
        );

        api.logging().logToOutput("HTTP cleanup task scheduled");
    }

    public void shutdown() {
        if (cleanupExecutor != null && !cleanupExecutor.isShutdown()) {
            api.logging().logToOutput("Shutting down HTTP cleanup executor...");
            cleanupExecutor.shutdown();
            try {
                if (!cleanupExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    cleanupExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                cleanupExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public RequestToBeSentAction handleHttpRequestToBeSent(HttpRequestToBeSent requestToBeSent) {
        if (!configPanel.isEnabled()) {
            return RequestToBeSentAction.continueWith(requestToBeSent);
        }

        // Check scope
        if (configPanel.isInScopeOnly() && !api.scope().isInScope(requestToBeSent.url())) {
            return RequestToBeSentAction.continueWith(requestToBeSent);
        }

        // Store request data for matching with response later
        Date requestTime = new Date();
        String tool = requestToBeSent.toolSource().toolType().toolName();
        int requestId = System.identityHashCode(requestToBeSent);

        RequestData requestData = new RequestData(requestToBeSent, requestTime, tool);
        pendingRequests.put(requestId, requestData);

        // For proxy, we'll get the response in ProxyResponseHandler
        // For other tools, we'll get it in handleHttpResponseReceived

        return RequestToBeSentAction.continueWith(requestToBeSent);
    }

    @Override
    public ResponseReceivedAction handleHttpResponseReceived(HttpResponseReceived responseReceived) {
        if (!configPanel.isEnabled()) {
            return ResponseReceivedAction.continueWith(responseReceived);
        }

        // Skip proxy responses - they're handled by ProxyResponseHandler
        if (responseReceived.toolSource().isFromTool(ToolType.PROXY)) {
            return ResponseReceivedAction.continueWith(responseReceived);
        }

        // Check scope
        if (configPanel.isInScopeOnly() && !api.scope().isInScope(responseReceived.initiatingRequest().url())) {
            return ResponseReceivedAction.continueWith(responseReceived);
        }

        // Find the matching request
        int requestId = System.identityHashCode(responseReceived.initiatingRequest());
        RequestData requestData = pendingRequests.remove(requestId);

        if (requestData != null) {
            Date responseTime = new Date();

            // Write to CSV immediately - no storage!
            csvWriter.writeEntry(
                    requestData.request,
                    responseReceived,
                    requestData.requestTime,
                    responseTime,
                    requestData.tool
            );
        } else {
            // Request not found (maybe from before extension loaded)
            // Write with current request and response
            Date now = new Date();
            String tool = responseReceived.toolSource().toolType().toolName();
            csvWriter.writeEntry(
                    responseReceived.initiatingRequest(),
                    responseReceived,
                    now,
                    now,
                    tool
            );
        }

        return ResponseReceivedAction.continueWith(responseReceived);
    }

    private void cleanupAbandonedRequests() {
        try {
            long currentTime = System.currentTimeMillis();
            long timeout = 5 * 60 * 1000; // 5 minutes

            int cleanedCount = 0;
            for (Map.Entry<Integer, RequestData> entry : pendingRequests.entrySet()) {
                long requestAge = currentTime - entry.getValue().requestTime.getTime();
                if (requestAge > timeout) {
                    RequestData data = pendingRequests.remove(entry.getKey());
                    if (data != null) {
                        // Write request-only entry for abandoned requests
                        csvWriter.writeEntry(data.request, null, data.requestTime, null, data.tool);
                        cleanedCount++;
                    }
                }
            }

            if (cleanedCount > 0) {
                api.logging().logToOutput("HTTP cleanup: removed " + cleanedCount + " abandoned requests");
            }
        } catch (Exception e) {
            api.logging().logToError("Error during HTTP cleanup: " + e.getMessage());
        }
    }
}
