package com.epam.gym.persistence;

import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

@MappedSuperclass
abstract class DatabaseRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
}
