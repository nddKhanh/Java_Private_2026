import com.antcolonywars.sdk.Bot;

public final class Main {
    public static void main(Bot bot) {
        System.out.println("Xin chào");
        bot.select("hq");
        bot.spawn("w1", "worker", 2);
    }
}
