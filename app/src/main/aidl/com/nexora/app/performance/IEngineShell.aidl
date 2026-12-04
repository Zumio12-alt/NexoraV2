package com.nexora.app.performance;

interface IEngineShell {
    String runReadOnlyProbe();
    String queryGameModes(String packageName);
    String queryGameConfigs(String packageName);
    String applyGameMode(String packageName, String mode);
    String resetGameMode(String packageName);
}
