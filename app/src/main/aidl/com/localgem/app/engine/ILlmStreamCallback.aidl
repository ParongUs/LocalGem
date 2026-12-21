package com.localgem.app.engine;

oneway interface ILlmStreamCallback {
    void onToken(String chunk);
    void onCompleted(int totalTokens, float tokensPerSec, boolean wasAborted);
    void onError(String message);
    void onThermalNotice(String notice);
}
