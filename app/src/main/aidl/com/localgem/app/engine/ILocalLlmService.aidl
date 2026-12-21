package com.localgem.app.engine;

import com.localgem.app.engine.ILlmStreamCallback;

interface ILocalLlmService {
    int loadModel(
        String modelPath,
        int nCtx,
        int nBatch,
        int nThreads,
        boolean kvQuantQ8,
        boolean useMmap
    );

    void unloadModel();

    void resetChat();

    void setThreads(int nThreads);

    void setThermalCooldownMs(int cooldownMs);

    void generateReply(
        String systemPrompt,
        String userPrompt,
        float temperature,
        float topP,
        float repeatPenalty,
        int maxTokens,
        boolean resetSessionFirst,
        ILlmStreamCallback callback
    );

    void abortGeneration();

    String getLoadedModelPath();

    int getEnginePid();

    String getSystemInfo();
}
