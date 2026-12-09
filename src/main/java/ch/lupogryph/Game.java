package ch.lupogryph;

import ch.lupogryph.Stock.Kind;
import io.quarkus.runtime.StartupEvent;
import io.quarkus.scheduler.Scheduled;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.operators.multi.processors.BroadcastProcessor;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.BadRequestException;

import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

@ApplicationScoped
public class Game {

    public static final double START_CASH = 10_000;
    public static final int HISTORY = 20;

    public record StockView(String symbol, String name, double price, double change, long owned,
                        List<Double> history) {}

    public record State(double cash, double total, boolean started, boolean lost, List<StockView> stocks) {}

    private final BroadcastProcessor<State> events = BroadcastProcessor.create();
    private final Random rnd = new Random();

    public Multi<State> events() {
        return events;
    }

    @Transactional
    void onStart(@Observes StartupEvent ev) {
        if (Account_.managed().count() == 0) {
            reset();
        }
    }

    @Transactional
    public synchronized State reset() {
        PricePoint_.managed().deleteAll();
        Stock_.managed().deleteAll();
        Account_.managed().deleteAll();
        var account = new Account();
        account.cash = START_CASH;
        account.persist();
        seed(Kind.VOLATILE, "NVB", "NovaBolt");
        seed(Kind.VOLATILE, "MNR", "MoonRush");
        seed(Kind.BUBBLE, "HYP", "HypeCloud");
        seed(Kind.BUBBLE, "CRN", "CryptoNest");
        seed(Kind.BUBBLE, "AIG", "AIgorithm");
        seed(Kind.STEADY, "STB", "SteadyBank");
        seed(Kind.STABLE, "HFD", "Helvetia Food");
        seed(Kind.STABLE, "ALW", "AlpenWater");
        seed(Kind.STABLE, "SRL", "SwissRail");
        seed(Kind.STABLE, "ZPH", "ZurichPharma");
        return publish();
    }

    private void seed(Kind kind, String symbol, String name) {
        var s = new Stock();
        s.kind = kind;
        s.symbol = symbol;
        s.name = name;
        s.price = s.prev = round(20 + rnd.nextDouble() * 180);
        s.peak = 60 + rnd.nextInt(60);
        s.persist();
        record(s);
    }

    private void record(Stock s) {
        var p = new PricePoint();
        p.stock = s;
        p.gen = s.age;
        p.price = s.price;
        p.persist();
        PricePoint_.managed().delete("stock = ?1 and gen <= ?2", s, s.age - HISTORY);
    }

    @Transactional
    public synchronized State start() {
        account().started = true;
        return publish();
    }

    @Transactional
    public synchronized State buy(String symbol, long qty) {
        var a = playable();
        var s = stock(symbol, qty);
        double cost = round(s.price * qty);
        if (s.price <= 0 || cost > a.cash) {
            throw new BadRequestException("Fonds insuffisants");
        }
        a.cash = round(a.cash - cost);
        s.owned += qty;
        return publish();
    }

    @Transactional
    public synchronized State sell(String symbol, long qty) {
        var a = playable();
        var s = stock(symbol, qty);
        if (qty > s.owned) {
            throw new BadRequestException("Pas assez d'actions");
        }
        a.cash = round(a.cash + s.price * qty);
        s.owned -= qty;
        return publish();
    }

    @Scheduled(every = "5s")
    @Transactional
    synchronized void tick() {
        var accounts = Account_.managed().listAll();
        if (accounts.isEmpty() || !accounts.getFirst().started || accounts.getFirst().lost) {
            return;
        }
        for (var s : Stock_.managed().listAll()) {
            s.prev = s.price;
            s.price = round(Math.max(0, s.price * (1 + changePercent(s) / 100)));
            s.age++;
            record(s);
        }
        publish();
    }

    @Transactional
    public State state() {
        return view(account(), Stock_.managed().listAll());
    }

    private double changePercent(Stock s) {
        return switch (s.kind) {
            case VOLATILE -> range(-25, 25);
            case BUBBLE -> s.age < s.peak ? range(0.2, 1.5)
                    : s.age < s.peak + 10 ? range(-4, 0.5)
                    : range(-25, -5);
            case STEADY -> range(0.1, 0.8);
            case STABLE -> range(-1.5, 1.5);
        };
    }

    private double range(double min, double max) {
        return min + rnd.nextDouble() * (max - min);
    }

    private Account account() {
        return Account_.managed().listAll().getFirst();
    }

    private Account playable() {
        var a = account();
        if (a.lost) {
            throw new BadRequestException("Partie terminée");
        }
        return a;
    }

    private Stock stock(String symbol, long qty) {
        if (qty <= 0) {
            throw new BadRequestException("Quantité invalide");
        }
        return Stock_.managed().list("symbol", symbol).stream().findFirst()
                .orElseThrow(() -> new BadRequestException("Action inconnue"));
    }

    private State publish() {
        var stocks = Stock_.managed().listAll();
        var a = account();
        if (a.started && !a.lost && total(a, stocks) <= 0) {
            a.lost = true;
        }
        var state = view(a, stocks);
        events.onNext(state);
        return state;
    }

    private double total(Account a, List<Stock> stocks) {
        return a.cash + stocks.stream().mapToDouble(s -> s.owned * s.price).sum();
    }

    private State view(Account a, List<Stock> stocks) {
        var history = PricePoint_.managed().list("order by gen").stream()
                .collect(Collectors.groupingBy(p -> p.stock.id, Collectors.mapping(p -> p.price, Collectors.toList())));
        var views = stocks.stream().sorted(Comparator.comparing(s -> s.id)).map(s -> new StockView(s.symbol, s.name, s.price,
                s.prev > 0 ? round((s.price - s.prev) / s.prev * 100) : 0, s.owned,
                history.getOrDefault(s.id, List.of()))).toList();
        return new State(a.cash, round(total(a, stocks)), a.started, a.lost, views);
    }

    private static double round(double v) {
        return Math.round(v * 100) / 100.0;
    }
}
