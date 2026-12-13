"""比较固定输入的任务处理基准，不用于真实模型耗时或质量归因。"""

import argparse
import json
import math
import statistics
from pathlib import Path


def compare(baseline, candidate):
    for field in ("scope", "chunks", "outputCharacters", "outputSha256", "javaVersion"):
        if field not in baseline or baseline[field] != candidate.get(field):
            raise ValueError(f"{field} 不一致，禁止计算提速倍率")

    def summary(report):
        values = []
        for sample in report.get("samples", []):
            if type(sample.get("warmup")) is not bool:
                raise ValueError("样本必须明确标注是否预热")
            value = sample.get("durationMs")
            if isinstance(value, bool) or not isinstance(value, (float, int)) or not math.isfinite(value) or value <= 0:
                raise ValueError("耗时必须为有效正数，缺失值不能按零参与比较")
            if not sample["warmup"]:
                values.append(value)
        if len(values) < 3:
            raise ValueError("至少需要三个非预热样本")
        return {"samples": len(values), "minMs": min(values),
                "medianMs": statistics.median(values), "maxMs": max(values)}

    before, after = summary(baseline), summary(candidate)
    return {"scope": baseline["scope"], "baseline": before, "candidate": after,
            "medianSpeedup": before["medianMs"] / after["medianMs"],
            "outputSha256": baseline["outputSha256"],
            "limitation": "局部受控任务基准，不包含模型、构建、浏览器或真实用户端到端耗时；样本不用于稳定 P95 结论"}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("baseline", type=Path)
    parser.add_argument("candidate", type=Path)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    try:
        result = compare(json.loads(args.baseline.read_text()), json.loads(args.candidate.read_text()))
    except (OSError, ValueError, TypeError, KeyError) as error:
        parser.error(str(error))
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n")
    print(f"任务处理中位数提速 {result['medianSpeedup']:.2f} 倍；仅限报告中的局部基准")


if __name__ == "__main__":
    main()
