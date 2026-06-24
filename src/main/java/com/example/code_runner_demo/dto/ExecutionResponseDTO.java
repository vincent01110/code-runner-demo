package com.example.code_runner_demo.dto;

import java.util.List;

public class ExecutionResponseDTO {
    private String status;       // "ok", "compile_error", "timeout", "runtime_error"
    private List<ResultDTO> results;
    private long wallTimeMs;
    private long peakRamKb;
    private String stderr;

    public ExecutionResponseDTO(String status, List<ResultDTO> results, long wallTimeMs, long peakRamKb, String stderr) {
        this.status = status;
        this.results = results;
        this.wallTimeMs = wallTimeMs;
        this.peakRamKb = peakRamKb;
        this.stderr = stderr;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public List<ResultDTO> getResults() {
        return results;
    }

    public void setResults(List<ResultDTO> results) {
        this.results = results;
    }

    public long getWallTimeMs() {
        return wallTimeMs;
    }

    public void setWallTimeMs(long wallTimeMs) {
        this.wallTimeMs = wallTimeMs;
    }

    public long getPeakRamKb() {
        return peakRamKb;
    }

    public void setPeakRamKb(long peakRamKb) {
        this.peakRamKb = peakRamKb;
    }

    public String getStderr() {
        return stderr;
    }

    public void setStderr(String stderr) {
        this.stderr = stderr;
    }
}
