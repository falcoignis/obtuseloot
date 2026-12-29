package obtuseloot.abilities.verbs;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Round 23. The poses an armor stand may be given: what each step of each limb is. */
class PoseTest {
    private static double[] with(MoreVerbs.Pose pose, int dial, int step) {
        var args = new ArrayList<>(List.of("4", "0", "0", "0", "0", "0"));
        args.set(dial, Integer.toString(step));
        return pose.angles(args);
    }

    @Test void everyStepOfALimbIsAnotherPoseAndMovesThatLimbOnlyALittle() {
        var pose = new MoreVerbs.Pose();
        var dials = pose.skill().dials();
        assertEquals(List.of("wide", "head", "body", "left", "right", "legs"), dials.stream().map(dial -> dial.name()).toList());
        // Where each limb's angles are among the eighteen.
        int[][] limbs = {null, {0, 3}, {3, 6}, {6, 9}, {9, 12}, {12, 18}};
        for (int dial = 1; dial < dials.size(); dial++) {
            var steps = new ArrayList<double[]>();
            for (int step = dials.get(dial).least(); step <= dials.get(dial).most(); step++) steps.add(with(pose, dial, step));
            assertTrue(steps.size() >= 8, dials.get(dial).name());
            for (int one = 0; one < steps.size(); one++) {
                assertEquals(18, steps.get(one).length);
                for (double angle : steps.get(one)) assertTrue(Math.abs(angle) < 180);
                for (int two = one + 1; two < steps.size(); two++) assertFalse(Arrays.equals(steps.get(one), steps.get(two)), dials.get(dial).name() + " " + one + " " + two);
                if (one == 0) continue;
                for (int at = 0; at < 18; at++) {
                    double moved = Math.abs(steps.get(one)[at] - steps.get(one - 1)[at]);
                    if (at < limbs[dial][0] || at >= limbs[dial][1]) assertEquals(0, moved, "only that limb moves");
                    // One arm goes over the top, from up at the side to up in front, which is one long way in numbers.
                    else assertTrue(moved <= 60 || dials.get(dial).name().matches("left|right") && one == 6 || dials.get(dial).name().equals("legs") && one == 7, dials.get(dial).name() + " step " + one + " moves by " + moved);
                }
            }
        }
    }

    @Test void theRightArmIsTheLeftSeenInAMirror() {
        var pose = new MoreVerbs.Pose();
        for (int step = 0; step < 10; step++) {
            double[] left = with(pose, 3, step), right = with(pose, 4, step);
            assertEquals(left[6], right[9]);
            assertEquals(left[7], -right[10], 0);
            assertEquals(left[8], -right[11], 0);
        }
    }
}
