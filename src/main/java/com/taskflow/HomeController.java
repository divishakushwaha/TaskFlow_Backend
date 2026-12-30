package com.taskflow;

import org.springframework.web.bind.annotation.*;

@RestController
public class HomeController {
    @GetMapping("/api/health")
    public String home() {
        return "TaskFlow API is running. See github.com/divishakushwaha/TaskFlow_Backend";
    }
}