package ch.lupogryph;

import io.quarkus.data.hibernate.ManagedEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;

@Entity
public class PricePoint extends ManagedEntity {
    @ManyToOne
    public Stock stock;
    public int gen;
    public double price;
}
