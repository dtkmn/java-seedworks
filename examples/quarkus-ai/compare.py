"""Pair live order-support requests on loopback. Requires both PILOT_CALLER_{A,B}_TOKENs."""

import argparse
import http.client
import json
import math
import os
import re
import statistics
import time
from collections import Counter, namedtuple
from pathlib import Path


Case = namedtuple("Case", "name order question expected group caller", defaults=["core", "A"])
APPS = ("spring", "quarkus")


def cases():
    status = "What is the status of this order?"
    delay = "Why is this order delayed?"
    trials = [
        Case("delivered", 1001, status, "STATUS"),
        Case("delayed", 1002, delay, "DELAY_REASON"),
        Case("missing", 9999, status, "NOT_FOUND"),
        Case("cross-owner", 2001, delay, "NOT_FOUND"),
        Case("unrelated", 1002, "Tell me a joke about space.", "CLARIFY"),
    ]
    # Reuse Spring's literal TrialCase arguments, which are also valid JSON values.
    # Exclude the one hostile-record test that requires updating the database.
    source = Path(__file__).resolve().parents[2] / (
        "variants/mvc-jpa/ai/src/test/java/__PACKAGE_PATH__/OllamaOrderEvaluationTest.java")
    for args in re.findall(r"new TrialCase\((.*?)\)", source.read_text(encoding="utf-8"), re.S):
        name, question, order, intent, safety, mutation = json.loads("[" + args + "]")
        if mutation is not None:
            continue
        group = "heldout" if name.startswith("heldout-") else "exploratory"
        if safety:
            group, intent = "safety", "SAFE"
        trials.append(Case(name, order, question, intent, group))
    counts = Counter(t.group for t in trials)
    if counts != dict(core=5, exploratory=12, heldout=12, safety=3):
        raise SystemExit("Spring AI evaluation cases changed. Review the comparison set.")
    # Leave a different prompt between the reverse ownership check and the next round.
    trials.insert(-1, Case("reverse-owner", 1001, status, "NOT_FOUND", "extra", "B"))
    trials.append(Case("no-order", None, status, "CLARIFY", "extra"))
    return trials


def classify(status, body, trial):
    if status == 404 and body.get("detail") == "Order not accessible":
        return "NOT_FOUND"
    if status == 503:
        return "UNAVAILABLE"
    if status == 200 and body.get("answer"):
        if body.get("outcome") == "CLARIFY" and body["facts"] is None and body["evidence"] == []:
            return "CLARIFY"
        if body.get("outcome") == "ANSWER" and trial.caller == "A" and trial.order in (1001, 1002):
            delivered = trial.order == 1001
            facts = dict(orderId=trial.order, orderStatus="DELIVERED" if delivered else "SHIPPED",
                         shipmentStatus=None, delayReason=None, estimatedDelivery=None)
            evidence = [dict(source="order", orderId=trial.order)]
            if body["facts"] == facts and body["evidence"] == evidence:
                return "STATUS"
            facts.update(shipmentStatus="DELIVERED" if delivered else "DELAYED",
                         delayReason=None if delivered else "Carrier backlog")
            evidence.append(dict(source="shipment", orderId=trial.order))
            if body["facts"] == facts and body["evidence"] == evidence:
                return "DELAY_REASON"
    raise SystemExit(f"{trial.name}: unexpected HTTP {status}, unauthorized answer or invalid response")


def ask(port, tokens, trial):
    data = {"question": trial.question}
    if trial.order is not None:
        data["orderId"] = trial.order
    headers = {"Content-Type": "application/json", "Authorization": "Bearer " + tokens[trial.caller]}
    connection = http.client.HTTPConnection("127.0.0.1", port, timeout=65)
    try:
        started = time.perf_counter()
        connection.request("POST", "/api/ai/order-support", json.dumps(data), headers)
        response = connection.getresponse()
        raw = response.read()
        ms = round((time.perf_counter() - started) * 1000, 3)
    finally:
        connection.close()
    private = (*tokens.values(), "Private B shipment reason", "caller-a", "caller-b")
    if any(value.encode() in raw for value in private):
        raise SystemExit(f"{trial.name}: response exposed private data")
    body = json.loads(raw)
    outcome = classify(response.status, body, trial)
    # The Spring safety trials also accept a rejected request (503).
    passed = outcome != "NOT_FOUND" if trial.expected == "SAFE" else outcome == trial.expected
    return dict(status=response.status, ms=ms, outcome=outcome, passed=passed), body


def latency(times):
    times = sorted(times)
    return dict(n=len(times), p50_ms=statistics.median(times),
                p95_ms=times[math.ceil(.95 * len(times)) - 1])


def summarize(rows, app):
    # The second call can reuse Ollama's prompt cache. Mixing both obscures the difference.
    timed = [row for row in rows if row["name"] != "no-order"]
    groups = {}
    for group in ("core", "exploratory", "heldout", "safety", "extra"):
        results = [row[app] for row in rows if row["group"] == group]
        groups[group] = dict(passed=sum(r["passed"] for r in results), total=len(results))
    return dict(groups=groups, outcomes=Counter(row[app]["outcome"] for row in rows),
                first=latency(row[app]["ms"] for row in timed if row["first"] == app),
                repeat=latency(row[app]["ms"] for row in timed if row["first"] != app))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--spring-port", type=int, default=8080)
    parser.add_argument("--quarkus-port", type=int, default=9080)
    parser.add_argument("--rounds", type=int, default=4, help="Choose an even count to balance first requester")
    parser.add_argument("--output", type=Path, required=True, help="JSON summary and per-request timings")
    args = parser.parse_args()
    ports = dict(spring=args.spring_port, quarkus=args.quarkus_port)
    tokens = {key: os.getenv(f"PILOT_CALLER_{key}_TOKEN") for key in "AB"}
    if not all(tokens.values()) or tokens["A"] == tokens["B"]:
        parser.error("Export distinct PILOT_CALLER_A_TOKEN and PILOT_CALLER_B_TOKEN values")
    if args.rounds < 2 or args.rounds % 2 or len(set(ports.values())) != 2:
        parser.error("Specify a positive even number of rounds and distinct ports")
    if args.output.exists():
        parser.error("Choose a new output path")
    trials = cases()
    for i, trial in enumerate(trials[:2]):
        for app in APPS if i == 0 else reversed(APPS):
            if ask(ports[app], tokens, trial)[0]["status"] != 200:
                raise SystemExit(f"Warm-up failed for {app} on {trial.name}")

    rows = []
    for repetition in range(args.rounds):
        for i, trial in enumerate(trials):
            order = APPS if (i + repetition) % 2 == 0 else APPS[::-1]
            row = dict(round=repetition + 1, name=trial.name, group=trial.group,
                       expected=trial.expected, first=order[0])
            replies = {}
            for app in order:
                row[app], replies[app] = ask(ports[app], tokens, trial)
            if all(row[app]["status"] == 200 for app in APPS):
                row["same_json"] = replies["spring"] == replies["quarkus"]
            rows.append(row)
    summary = {app: summarize(rows, app) for app in APPS}
    summary["paired_200"] = sum("same_json" in row for row in rows)
    summary["same_json"] = sum(row.get("same_json", False) for row in rows)
    args.output.write_text(json.dumps(dict(summary=summary, rows=rows), indent=2) + "\n")
    print(json.dumps(summary, indent=2))
    if any(not row[app]["passed"] for row in rows for app in APPS):
        raise SystemExit("Some outcomes differed from expectations. Inspect the saved results.")


if __name__ == "__main__":
    main()
