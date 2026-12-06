import copy
import unittest

from compare_task_performance import compare


class PerformanceComparisonTest(unittest.TestCase):
    def report(self, values):
        return {"scope": "受控任务", "chunks": 10, "outputCharacters": 100,
                "outputSha256": "a" * 64, "javaVersion": "21",
                "samples": [{"warmup": True, "durationMs": 999}]
                + [{"warmup": False, "durationMs": value} for value in values]}

    def test_uses_medians_and_keeps_sample_scope(self):
        result = compare(self.report([10, 20, 90]), self.report([5, 10, 100]))
        self.assertEqual(result["medianSpeedup"], 2)
        self.assertEqual(result["baseline"]["samples"], 3)
        self.assertEqual(result["candidate"]["maxMs"], 100)
        self.assertIn("不包含模型", result["limitation"])

    def test_changed_output_or_environment_cannot_be_speedup(self):
        original = self.report([1, 2, 3])
        for field in ["scope", "chunks", "outputCharacters", "outputSha256", "javaVersion"]:
            with self.subTest(field=field):
                changed = copy.deepcopy(original)
                changed[field] = "已变化"
                with self.assertRaises(ValueError):
                    compare(original, changed)

    def test_missing_invalid_and_insufficient_measurements_are_rejected(self):
        for values in [[1, 2], [0, 1, 2], [None, 1, 2], [float("nan"), 1, 2], [True, 1, 2]]:
            with self.subTest(values=values), self.assertRaises(ValueError):
                compare(self.report([1, 2, 3]), self.report(values))


if __name__ == "__main__":
    unittest.main()
