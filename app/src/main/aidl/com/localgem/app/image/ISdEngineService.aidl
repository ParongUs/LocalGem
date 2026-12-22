package com.localgem.app.image;

import com.localgem.app.image.ISdProgressCallback;

interface ISdEngineService {
    void generateImage(
        String modelPath,
        String prompt,
        String negativePrompt,
        int width,
        int height,
        int steps,
        float cfgScale,
        long seed,
        String sampler,
        int nThreads,
        String outputPngPath,
        String previewPngPath,
        ISdProgressCallback callback
    );

    void cancelGeneration();

    int getEnginePid();
}
