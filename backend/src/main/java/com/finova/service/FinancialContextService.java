package com.finova.service;

import com.finova.dto.ai.FinancialContextSnapshotDto;

public interface FinancialContextService {

    FinancialContextSnapshotDto buildFinancialContext(Long userId, Integer month, Integer year);

    String serializeContextForPrompt(FinancialContextSnapshotDto snapshot);
}
