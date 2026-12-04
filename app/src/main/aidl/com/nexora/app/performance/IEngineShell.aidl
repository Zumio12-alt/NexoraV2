package com.nexora.app.performance;

interface IEngineShell {
    String runReadOnlyProbe();
    String queryGameModes(String packageName);
    String queryGameConfigs(String packageName);
    String applyGameConfig(String packageName, String fps, String downscale);
    String applyGameMode(String packageName, String mode);
    String resetGameMode(String packageName);
}
