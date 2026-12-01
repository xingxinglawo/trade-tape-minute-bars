import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

public class Bars {
    record Tick(String symbol, Instant at, long sequence, BigDecimal price, int shares) {}
    record Bar(BigDecimal open, BigDecimal high, BigDecimal low, BigDecimal close, long shares) {}

    static Map<Instant,Bar> summarize(List<Tick> ticks, String symbol) {
        Map<Long,Tick> sequences = new HashMap<>();
        for (Tick tick : ticks) {
            if (!symbol.equals(tick.symbol())) continue;
            if (tick.price().signum() <= 0 || tick.shares() <= 0) throw new IllegalArgumentException("Price and size must be positive");
            Tick prior = sequences.putIfAbsent(tick.sequence(), tick);
            if (prior != null && (!prior.at().equals(tick.at()) || prior.shares() != tick.shares()
                    || prior.price().compareTo(tick.price()) != 0)) throw new IllegalArgumentException("Conflicting sequence");
        }
        List<Tick> sorted = sequences.values().stream()
            .sorted(Comparator.comparing(Tick::at).thenComparingLong(Tick::sequence)).toList();
        Map<Instant,Bar> bars = new TreeMap<>();
        for (Tick tick : sorted) {
            Instant minute = tick.at().truncatedTo(ChronoUnit.MINUTES);
            BigDecimal price = tick.price();
            Bar current = bars.get(minute);
            Bar updated = current == null ? new Bar(price,price,price,price,tick.shares())
                : new Bar(current.open(),current.high().max(price),current.low().min(price),price,
                    Math.addExact(current.shares(),tick.shares()));
            bars.put(minute, updated);
        }
        return bars;
    }

    record Correction(Map<Instant,Bar> original, Map<Instant,Bar> revised) {}

    static Correction previewCancellation(List<Tick> ticks,String symbol,long sequence) {
        var original=summarize(ticks,symbol);
        var remaining=ticks.stream().filter(t -> !symbol.equals(t.symbol()) || t.sequence()!=sequence).toList();
        return new Correction(original,summarize(remaining,symbol));
    }

    public static void main(String[] args) throws Exception {
        String symbol = args.length == 0 ? "DEMO" : args[0];
        var ticks = new ArrayList<Tick>();
        for (String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of("trades.tsv")).stream().skip(1).toList()) {
            String[] fields = line.split("\t");
            ticks.add(new Tick(fields[0],Instant.parse(fields[1]),Long.parseLong(fields[2]),
                new BigDecimal(fields[3]),Integer.parseInt(fields[4])));
        }
        if (args.length==2) {
            var preview=previewCancellation(ticks,symbol,Long.parseLong(args[1]));
            System.out.println("Original "+preview.original());
            System.out.println("Revised  "+preview.revised());
        } else {
            summarize(ticks,symbol).forEach((minute,bar) -> System.out.println(minute+" "+bar));
        }
    }
}
