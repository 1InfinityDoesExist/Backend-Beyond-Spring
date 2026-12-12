package com.codivora.education.backend.kafka;

record PartitionRecord(int partition, EventRecord record) {}
