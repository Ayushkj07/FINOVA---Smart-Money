package com.finova.dto.ai;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public class BudgetAnalysisRequest {

    @Min(1)
    @Max(12)
    private Integer month;

    @Min(2000)
    @Max(2100)
    private Integer year;

    @Size(max = 10)
    private String language = "en";

    @Size(max = 2000)
    private String question;

    public Integer getMonth() { return month; }
    public void setMonth(Integer month) { this.month = month; }
    public Integer getYear() { return year; }
    public void setYear(Integer year) { this.year = year; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }
}
