import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class Verify {
    static Bars.Tick tick(String symbol, String time, long sequence, String price, int volume) {
        return new Bars.Tick(symbol, Instant.parse("2026-11-30T01:" + time + "Z"), sequence,
            new BigDecimal(price), volume);
    }

    public static void main(String[] args) {
        var first=tick("DEMO","30:00",1,"10.00",100);
        var low=tick("DEMO","30:10",2,"9.90",40);
        var high=tick("DEMO","30:40",3,"10.30",60);
        var next=tick("DEMO","31:00",4,"10.10",20);
        var result=Bars.summarize(List.of(high,low,first,low,next,tick("ALT","30:40",1,"100",1)), "DEMO");
        var expected=new Bars.Bar(first.price(),high.price(),low.price(),high.price(),200);
        if (result.size()!=2 || !expected.equals(result.get(first.at())) || result.get(next.at()).shares()!=20) {
            throw new AssertionError(result);
        }
        var replay=List.of(high,low,first,low,next);
        var correction=Bars.previewCancellation(replay,"DEMO",3);
        var adjusted=new Bars.Bar(first.price(),first.price(),low.price(),low.price(),140);
        if (!correction.original().get(first.at()).equals(expected)
            || !correction.revised().get(first.at()).equals(adjusted)
            || !correction.original().get(next.at()).equals(correction.revised().get(next.at()))) {
            throw new AssertionError(correction);
        }
        try {
            Bars.summarize(List.of(low,tick("DEMO","30:10",2,"9.91",40)),"DEMO");
            throw new AssertionError("Conflicting sequence accepted");
        } catch (IllegalArgumentException expectedConflict) {
            System.out.println("PASS: out-of-order, replay, minute boundary, symbol isolation, sequence conflict");
        }
    }
}
