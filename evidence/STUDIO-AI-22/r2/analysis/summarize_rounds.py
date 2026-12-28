import json
from pathlib import Path

base = Path(r"D:\dev\ddsoft-oa-service\evidence\STUDIO-AI-22")
files = {
    "r1": base / "r1" / "eval-results-r1.json",
    "iter1": base / "r2" / "iter1" / "eval-results-iter1.json",
    "iter2": base / "r2" / "iter2" / "eval-results-iter2.json",
    "iter3": base / "r2" / "iter3" / "eval-results-iter3.json",
    "final": base / "r2" / "eval-results-r2.json",
}

for k, p in files.items():
    if not p.exists():
        print(k, "MISSING")
        continue
    j = json.loads(p.read_text(encoding="utf-8"))
    a = j.get("aggregate", {})
    print("==", k, "generatedAt=", j.get("generatedAt"), "samples=", len(j.get("results", [])))
    for key in [
        "meanSsim", "meanBlockStructureConsistency", "meanComponentMappingCoverage",
        "meanTextAccuracy", "meanChartRecognition", "convergedCount", "checkPassCounts",
        "domPlusVlmCount", "degradedCount", "succeededCount", "runtimeFailureCount",
    ]:
        if key in a:
            print("  ", key, "=", a[key])
    print("   aggregate keys:", sorted(a.keys()))
    for r in j.get("results", []):
        m = r["metrics"]
        print("   ", r["sampleId"], {
            "ssim": round(m["ssim"], 4),
            "block": round(m["blockStructureConsistency"], 4),
            "text": round(m["textAccuracy"], 4),
            "comp": round(m["componentMappingCoverage"], 4),
            "chart": round(m["chartRecognition"], 4),
            "conv": m.get("converged"),
            "mode": r.get("mode"),
            "degraded": r.get("degraded"),
            "modelKey": r.get("modelKey"),
            "rounds": m.get("diffRounds"),
            "usage": r.get("usage"),
        })
