package ch.lupogryph;

import io.quarkus.data.hibernate.ManagedEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Entity
public class Stock extends ManagedEntity {

    public enum Kind { VOLATILE, BUBBLE, STEADY, STABLE }

    public String symbol;
    public String name;
    @Enumerated(EnumType.STRING)
    public Kind kind;
    public double price;
    public double prev;
    public long owned;
    /** Number of ticks played since the game started. */
    public int age;
    /** BUBBLE only: number of ticks the stock keeps rising before it turns. */
    public int peak;
}
