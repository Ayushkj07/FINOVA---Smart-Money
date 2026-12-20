package com.finova.service;

import com.finova.dto.education.EducationDtos.*;

import java.util.List;

public interface LearningHubLinkService {
    List<LearningResourceDto> listResources(String category, String learningPath, String status);
    List<LearningCategoryDto> listCategories();
    LearningResourceDetailDto getResourceDetail(Long id);
    LinkHealthSummaryDto getLinkHealthSummary();
    VerifyLinksTriggerResponse triggerVerifyAllLinks(boolean sync);
    LearningResourceDto verifySingleResource(Long id);
    LearningResourceDto replaceResourceUrl(Long id, ReplaceLearningUrlRequest request);
    LearningResourceDto updateResourceStatus(Long id, UpdateLearningStatusRequest request);
    void validatePublicHttpUrl(String rawUrl);
}
