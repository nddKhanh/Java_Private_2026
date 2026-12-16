import com.antcolonywars.client.GameState;
import com.antcolonywars.core.*;
import com.antcolonywars.sdk.Bot;
import java.util.*;
import java.util.stream.*;

public final class Main {
    public static void main(Bot bot) {
        System.out.println("Xin chào");
        bot.select("hq");
        bot.spawn("w1", "worker", "right");
    }
}
