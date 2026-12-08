package com.heritagequest.reward_service.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "reward_write_lock")
public class RewardWriteLock {
    public static final int ID = 1;

    @Id
    private int id;

    protected RewardWriteLock() {}

    public RewardWriteLock(int id) {
        this.id = id;
    }
}
