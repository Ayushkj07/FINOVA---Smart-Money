package com.finova.service;

import java.nio.file.Path;

public interface QuarantineService {

    Path stageTemporaryFile(String scanId, byte[] bytes);

    void cleanupTemporaryFile(Path tempPath);

    String quarantineFile(Long userId, String scanId, byte[] rawBytes, String classificationReason);
}
