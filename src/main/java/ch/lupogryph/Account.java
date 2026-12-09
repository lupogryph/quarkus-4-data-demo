package ch.lupogryph;

import io.quarkus.data.hibernate.ManagedEntity;
import jakarta.persistence.Entity;

@Entity
public class Account extends ManagedEntity {
    public double cash;
    public boolean started;
    public boolean lost;
}
