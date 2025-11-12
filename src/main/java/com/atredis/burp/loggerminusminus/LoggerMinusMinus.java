package com.slime.burp.loggerminusminus;

import burp.api.montoya.BurpExtension;
import burp.api.montoya.MontoyaApi;
import burp.api.montoya.core.Registration;

public class LoggerMinusMinus implements BurpExtension {

    private MontoyaApi api;
    private CSVStreamWriter csvWriter;
    private HttpRequestHandler httpHandler;
    private ProxyHandler proxyHandler;
    private Registration httpHandlerRegistration;
    private Registration proxyHandlerRegistration;

    @Override
    public void initialize(MontoyaApi api) {
        this.api = api;
        api.extension().setName("Logger--");

        // Create configuration panel
        ConfigPanel configPanel = new ConfigPanel(api);

        // Create CSV writer
        this.csvWriter = new CSVStreamWriter(api, configPanel);

        // Register file change listener to properly close/reopen files
        configPanel.addFileChangeListener(newFile -> csvWriter.onFileChanged());

        // Register HTTP handler to capture all tools
        this.httpHandler = new HttpRequestHandler(api, csvWriter, configPanel);
        this.httpHandlerRegistration = api.http().registerHttpHandler(httpHandler);

        // Register proxy response handler for proxy-specific responses
        this.proxyHandler = new ProxyHandler(api, csvWriter, configPanel);
        this.proxyHandlerRegistration = api.proxy().registerResponseHandler(proxyHandler);

        // Register UI
        api.userInterface().registerSuiteTab("Logger--", configPanel);

        // Register unload handler
        api.extension().registerUnloadingHandler(this::cleanup);

        api.logging().logToOutput("Logger-- loaded successfully!");
    }

    private void cleanup() {
        api.logging().logToOutput("Logger-- unloading...");

        // Deregister handlers
        if (httpHandlerRegistration != null) {
            httpHandlerRegistration.deregister();
        }
        if (proxyHandlerRegistration != null) {
            proxyHandlerRegistration.deregister();
        }

        // Shutdown cleanup threads
        if (httpHandler != null) {
            httpHandler.shutdown();
        }
        if (proxyHandler != null) {
            proxyHandler.shutdown();
        }

        // Close CSV file
        if (csvWriter != null) {
            csvWriter.close();
        }

        api.logging().logToOutput("Logger-- unloaded successfully");
    }
}
