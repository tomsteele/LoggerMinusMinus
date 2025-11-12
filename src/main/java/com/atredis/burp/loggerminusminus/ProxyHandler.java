package com.slime.burp.loggerminusminus;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.proxy.http.*;

import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ProxyHandler implements burp.api.montoya.proxy.http.ProxyResponseHandler {

    private final MontoyaApi api;
    private final CSVStreamWriter csvWriter;
    private final ConfigPanel configPanel;

    // Store request times for proxy requests
    private final Map<Integer, ProxyRequestData> proxyRequests = new ConcurrentHashMap<>();
    private final ScheduledExecutorService cleanupExecutor;

    private record ProxyRequestData(Date requestTime) {
    }

    public ProxyHandler(MontoyaApi api, CSVStreamWriter csvWriter, ConfigPanel configPanel) {
        this.api = api;
        this.csvWriter = csvWriter;
        this.configPanel = configPanel;

        // Start periodic cleanup task
        this.cleanupExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "LoggerMinusMinus-ProxyCleanup");
            t.setDaemon(true);
            return t;
        });

        cleanupExecutor.scheduleAtFixedRate(
            this::cleanupAbandonedRequests,
            60, // initial delay
            60, // period
            TimeUnit.SECONDS
        );

        api.logging().logToOutput("Proxy cleanup task scheduled");
    }

    public void shutdown() {
        if (cleanupExecutor != null && !cleanupExecutor.isShutdown()) {
            api.logging().logToOutput("Shutting down Proxy cleanup executor...");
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
    public ProxyResponseReceivedAction handleResponseReceived(InterceptedResponse interceptedResponse) {
        // Just track the request time when response is first received
        if (!configPanel.isEnabled()) {
            return ProxyResponseReceivedAction.continueWith(interceptedResponse);
        }

        if (configPanel.isInScopeOnly() && !api.scope().isInScope(interceptedResponse.initiatingRequest().url())) {
            return ProxyResponseReceivedAction.continueWith(interceptedResponse);
        }

        int requestId = System.identityHashCode(interceptedResponse.initiatingRequest());
        proxyRequests.put(requestId, new ProxyRequestData(new Date()));

        return ProxyResponseReceivedAction.continueWith(interceptedResponse);
    }

    @Override
    public ProxyResponseToBeSentAction handleResponseToBeSent(InterceptedResponse interceptedResponse) {
        if (!configPanel.isEnabled()) {
            return ProxyResponseToBeSentAction.continueWith(interceptedResponse);
        }

        if (configPanel.isInScopeOnly() && !api.scope().isInScope(interceptedResponse.initiatingRequest().url())) {
            return ProxyResponseToBeSentAction.continueWith(interceptedResponse);
        }

        // This is the final response being sent - write to CSV
        int requestId = System.identityHashCode(interceptedResponse.initiatingRequest());
        ProxyRequestData data = proxyRequests.remove(requestId);

        Date requestTime = data != null ? data.requestTime : new Date();
        Date responseTime = new Date();

        csvWriter.writeEntry(
                interceptedResponse.initiatingRequest(),
                interceptedResponse,
                requestTime,
                responseTime,
                "Proxy"
        );

        return ProxyResponseToBeSentAction.continueWith(interceptedResponse);
    }

    private void cleanupAbandonedRequests() {
        try {
            long currentTime = System.currentTimeMillis();
            long timeout = 5 * 60 * 1000; // 5 minutes

            int cleanedCount = 0;
            for (Map.Entry<Integer, ProxyRequestData> entry : proxyRequests.entrySet()) {
                long requestAge = currentTime - entry.getValue().requestTime.getTime();
                if (requestAge > timeout) {
                    if (proxyRequests.remove(entry.getKey()) != null) {
                        cleanedCount++;
                    }
                }
            }

            if (cleanedCount > 0) {
                api.logging().logToOutput("Proxy cleanup: removed " + cleanedCount + " abandoned requests");
            }
        } catch (Exception e) {
            api.logging().logToError("Error during Proxy cleanup: " + e.getMessage());
        }
    }
}
