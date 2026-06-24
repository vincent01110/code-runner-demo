package com.example.code_runner_demo.controllers;

import com.example.code_runner_demo.dto.ExecutionResponseDTO;
import com.example.code_runner_demo.dto.ResultDTO;
import com.example.code_runner_demo.dto.SubmissionDTO;
import com.example.code_runner_demo.services.ExecuterService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CodeRunnerController {
    private final ExecuterService executerService;

    @Autowired
    public CodeRunnerController(ExecuterService executerService) {
        this.executerService = executerService;
    }

    @PostMapping("/submit")
    public ResponseEntity<ExecutionResponseDTO> submit(@RequestBody SubmissionDTO submission) {
        ExecutionResponseDTO result = this.executerService.getResult(submission);
        return ResponseEntity.ok(result);
    }
}
