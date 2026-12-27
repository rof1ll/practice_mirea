package sim;

import java.util.Locale;
import static sim.DrivingModel.*;

public final class Sweep {
    public static void main(String[] args) {
        System.out.println("steps,gas_seconds,final_y,elapsed_seconds,status");
        for (int n = 420; n <= 660; n++) {
            var model = new DrivingModel();
            model.start();
            for (int i = 0; i < MAX_SECONDS * STEPS_PER_SECOND
                    && model.state().status() == Status.RUNNING; i++) {
                model.tick(new Input(i < n, i >= n, 0));
            }
            var state = model.state();
            System.out.printf(Locale.ROOT, "%d,%.4f,%.4f,%.4f,%s%n",
                    n, n * STEP, state.y(), state.seconds(), state.status());
        }
    }
}
