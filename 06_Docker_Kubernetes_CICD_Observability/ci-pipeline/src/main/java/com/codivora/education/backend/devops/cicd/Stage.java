package com.codivora.education.backend.devops.cicd;

import java.util.function.Supplier;

record Stage(String name, Supplier<StageResult> action) {}
