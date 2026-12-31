"""python3 scripts/power/test_get_rides.py"""
import unittest

from get_rides import has_possible_power, has_steady_power

HEADER = "secs,km,power,hr,cad,alt\n"


def climb(watts, cadence=80):
    """10 minutes at 4 m/s and 5 %: lifting 70 kg + bike takes 155 W"""
    return HEADER + "".join(f"{s},{s * 0.004:.4f},{watts},,{cadence},{s * 0.2:.1f}\n" for s in range(600))


class PowerDataTest(unittest.TestCase):
    def test_a_climb_needs_at_least_the_power_to_lift_the_rider(self):
        self.assertTrue(has_possible_power([(70, climb(200))]))
        self.assertFalse(has_possible_power([(70, climb(100))]))

    def test_without_a_climb_the_power_cannot_be_checked(self):
        flat = HEADER + "".join(f"{s},{s * 0.008:.4f},200,,80,10\n" for s in range(600))
        self.assertFalse(has_possible_power([(70, flat)]))

    def test_a_dropout_is_not_steady(self):
        self.assertTrue(has_steady_power(climb(200)))
        self.assertTrue(has_steady_power(climb(200) + "600,2.4,0,,0,120\n"))
        self.assertFalse(has_steady_power(climb(0)))


if __name__ == "__main__":
    unittest.main()
