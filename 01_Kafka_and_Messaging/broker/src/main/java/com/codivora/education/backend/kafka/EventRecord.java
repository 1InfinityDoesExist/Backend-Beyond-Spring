package com.codivora.education.backend.kafka;

record EventRecord(long offset, String key, String value) {}
