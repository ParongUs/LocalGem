package com.localgem.app.image;

oneway interface ISdProgressCallback {
    void onProgress(String stage, int step, int totalSteps, String previewPath);
    void onCompleted(String imagePath, int width, int height, long elapsedMs);
    void onError(String message);
}
