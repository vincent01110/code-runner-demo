package com.example.code_runner_demo.dto;

import java.util.List;

public class ResultDTO {
    private int testCase;
    private boolean passed;
    private String actual;
    private String expected;
    private double runtimeMs;
    private String error;

    public ResultDTO() {
    }

    public ResultDTO(int testCase, boolean passed, String actual, String expected, double runtimeMs, String error) {
        this.testCase = testCase;
        this.passed = passed;
        this.actual = actual;
        this.expected = expected;
        this.runtimeMs = runtimeMs;
        this.error = error;
    }

    public int getTestCase() {
        return testCase;
    }

    public void setTestCase(int testCase) {
        this.testCase = testCase;
    }

    public boolean isPassed() {
        return passed;
    }

    public void setPassed(boolean passed) {
        this.passed = passed;
    }

    public String getActual() {
        return actual;
    }

    public void setActual(String actual) {
        this.actual = actual;
    }

    public String getExpected() {
        return expected;
    }

    public void setExpected(String expected) {
        this.expected = expected;
    }

    public double getRuntimeMs() {
        return runtimeMs;
    }

    public void setRuntimeMs(double runtimeMs) {
        this.runtimeMs = runtimeMs;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }
}
