package com.codivora.education.backend.micro.saga;

record SagaStep(String name, SagaAction action, SagaAction compensation) {}
