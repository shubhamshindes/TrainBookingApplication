package com.example.IRCTC.rag;

import java.util.List;

public record AssistantRequest(String question, List<AssistantTurn> history) {}
