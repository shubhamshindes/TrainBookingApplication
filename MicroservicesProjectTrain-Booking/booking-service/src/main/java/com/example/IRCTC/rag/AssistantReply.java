package com.example.IRCTC.rag;

import java.util.List;
import java.time.Instant;

public record AssistantReply(String answer, List<String> sources, Instant liveDataUpdatedAt) {}
