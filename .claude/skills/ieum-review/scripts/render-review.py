#!/usr/bin/env python3
"""findings.json + review-meta.env → 리뷰 마크다운.

JSON→마크다운은 판단이 아니라 결정적 변환이라 스크립트가 맡는다.
LLM 에게 맡기면 실행할 때마다 결과가 흔들린다.

표준 라이브러리만 쓴다. 외부 패키지 의존 금지.

사용법:
    render-review.py [--findings PATH] [--meta PATH] [--out PATH] [--stdout]
"""

import argparse
import json
import os
import re
import sys

SEVERITY_ORDER = {"blocker": 0, "major": 1, "minor": 2, "nit": 3}
SEVERITY_LABEL = {
    "blocker": "blocker",
    "major": "major",
    "minor": "minor",
    "nit": "nit",
}

EXT_LANG = {
    ".py": "python", ".go": "go", ".js": "javascript", ".jsx": "jsx",
    ".ts": "typescript", ".tsx": "tsx", ".java": "java", ".kt": "kotlin", ".kts": "kotlin",
    ".rb": "ruby", ".php": "php", ".rs": "rust", ".c": "c", ".h": "c",
    ".cc": "cpp", ".cpp": "cpp", ".hpp": "cpp", ".cs": "csharp",
    ".sh": "bash", ".bash": "bash", ".zsh": "bash", ".sql": "sql",
    ".yml": "yaml", ".yaml": "yaml", ".json": "json", ".toml": "toml",
    ".xml": "xml", ".html": "html", ".css": "css", ".scss": "scss",
    ".vue": "vue", ".svelte": "svelte", ".md": "markdown",
    ".tf": "hcl", ".gradle": "groovy", ".swift": "swift", ".dart": "dart",
    ".proto": "protobuf", ".ini": "ini", ".env": "dotenv",
}


def warn(msg):
    print("[render-review] 경고: %s" % msg, file=sys.stderr)


def die(msg, code=2):
    print("[render-review] 오류: %s" % msg, file=sys.stderr)
    sys.exit(code)


def read_meta(path):
    """review-meta.env 파싱. 값에 '=' 가 있어도 안전하게 split('=', 1)."""
    meta = {}
    if not os.path.exists(path):
        return meta
    with open(path, "r", encoding="utf-8", errors="replace") as fh:
        for raw in fh:
            line = raw.rstrip("\n").rstrip("\r")
            if not line or line.lstrip().startswith("#") or "=" not in line:
                continue
            key, value = line.split("=", 1)
            key = key.strip()
            if not re.match(r"^[A-Za-z_][A-Za-z0-9_]*$", key):
                continue
            meta[key] = value.strip()
    return meta


def truthy(value):
    """'1'/'true'/'yes' 는 참. 빈 값은 '모름'이라 거짓으로 취급하지 않는다 → None."""
    if value is None or value == "":
        return None
    return value.strip().lower() in ("1", "true", "yes", "on")


def fence_for(text):
    """인용 안에 백틱이 있으면 펜스 백틱 개수를 늘려 깨지지 않게 한다."""
    longest = 0
    for run in re.findall(r"`+", text or ""):
        longest = max(longest, len(run))
    return "`" * max(3, longest + 1)


def lang_for(path):
    _, ext = os.path.splitext(path or "")
    return EXT_LANG.get(ext.lower(), "")


def code_block(text, path=""):
    body = (text or "").rstrip("\n")
    if not body:
        return "_(근거 인용 없음)_"
    fence = fence_for(body)
    return "%s%s\n%s\n%s" % (fence, lang_for(path), body, fence)


def sev_key(finding):
    sev = (finding.get("severity") or "").lower()
    return (SEVERITY_ORDER.get(sev, 99), str(finding.get("id") or ""))


def render_finding(finding, index):
    fid = finding.get("id") or "F%d" % index
    sev = (finding.get("severity") or "?").lower()
    title = finding.get("title") or "(제목 없음)"
    path = finding.get("file") or "(파일 미지정)"
    line = finding.get("line")
    loc = "`%s`" % path if line in (None, "") else "`%s:%s`" % (path, line)

    out = ["### [%s] %s — %s" % (SEVERITY_LABEL.get(sev, sev), fid, title), ""]
    out.append("- 위치: %s" % loc)

    review = finding.get("review") or {}
    status = review.get("status")
    if status:
        note = review.get("note")
        frm = review.get("from")
        bits = [status]
        if frm and frm.lower() != sev:
            bits.append("(원래 %s → %s)" % (frm, sev))
        detail = " ".join(bits)
        out.append("- 검증: %s%s" % (detail, ("  — " + note) if note else ""))

    confidence = finding.get("confidence")
    if confidence:
        out.append("- 확신도: %s" % confidence)
    if finding.get("auto_fixable") is True:
        out.append("- 자동 수정 대상: 예")
    elif finding.get("auto_fixable") is False:
        out.append("- 자동 수정 대상: 아니오")
    if finding.get("duplicate_of"):
        out.append("- 기존 코멘트와 중복: %s" % finding["duplicate_of"])

    out.append("")
    out.append("**근거**")
    out.append("")
    out.append(code_block(finding.get("evidence"), path))
    out.append("")
    if finding.get("why"):
        out.append("**문제**  %s" % finding["why"])
        out.append("")
    if finding.get("fix"):
        out.append("**수정 방향**  %s" % finding["fix"])
        out.append("")
    return "\n".join(out)


def severity_distribution(findings):
    counts = {}
    for finding in findings:
        sev = (finding.get("severity") or "?").lower()
        counts[sev] = counts.get(sev, 0) + 1
    parts = []
    for sev in ("blocker", "major", "minor", "nit"):
        if counts.get(sev):
            parts.append("%s %d" % (sev, counts[sev]))
    for sev in sorted(counts):
        if sev not in SEVERITY_ORDER:
            parts.append("%s %d" % (sev, counts[sev]))
    return " / ".join(parts) if parts else "없음"


def build_header(meta, data):
    mode = meta.get("MODE", "")
    lines = []
    if mode == "pr":
        lines.append("# 코드 리뷰: PR #%s" % meta.get("PR_NUMBER", "?"))
        lines.append("")
        if meta.get("PR_WEB_URL"):
            lines.append("- PR: %s" % meta["PR_WEB_URL"])
        lines.append("- 브랜치: `%s` → `%s`"
                     % (meta.get("SOURCE_BRANCH", "?"), meta.get("TARGET_BRANCH", "?")))
        if meta.get("PR_AUTHOR"):
            lines.append("- 작성자: @%s" % meta["PR_AUTHOR"])
        state = meta.get("PR_STATE", "")
        if state:
            lines.append("- 상태: %s" % state)
        pipeline = meta.get("PIPELINE_STATUS", "")
        lines.append("- 파이프라인: %s" % (pipeline if pipeline else "(정보 없음)"))
    else:
        lines.append("# 코드 리뷰: %s" % meta.get("BRANCH", meta.get("ISSUE_KEY", "(브랜치)")))
        lines.append("")
        lines.append("- 브랜치: `%s` → `%s`"
                     % (meta.get("SOURCE_BRANCH", "?"), meta.get("TARGET_BRANCH", "?")))

    lines.append("- 리뷰 일시: %s" % meta.get("DATE", "(미기록)"))
    lines.append("- 범위: `%s..%s` — 파일 %s개, 커밋 %s개"
                 % ((meta.get("BASE_SHA", "") or "?")[:12],
                    (meta.get("HEAD_SHA", "") or "?")[:12],
                    meta.get("FILE_COUNT", "?"), meta.get("COMMIT_COUNT", "?")))
    verdict = data.get("verdict")
    if verdict:
        lines.append("- **판정: %s**" % verdict)
    lines.append("")
    return lines


def build_warnings(meta):
    notes = []
    if truthy(meta.get("HAS_CONFLICTS")):
        notes.append("이 PR 은 충돌 상태다 (`merge_status=%s`). 자동 수정은 거부된다."
                     % meta.get("MERGE_STATUS", "?"))
    elif meta.get("HAS_CONFLICTS", "") == "" and meta.get("MODE") == "pr":
        notes.append("충돌 여부를 확인하지 못했다. GitHub 가 아직 계산 중일 수 있다.")
    if truthy(meta.get("PR_DRAFT")):
        notes.append("Draft PR 이다. 아직 작업 중일 수 있다.")
    if meta.get("MODE") == "pr" and meta.get("BASE_FALLBACK") == "merge-base":
        notes.append("base 커밋을 받지 못해 현재 타겟 브랜치로 분기점을 계산했다. "
                     "PR 이 리베이스됐다면 GitHub 이 보는 diff 와 달라질 수 있다.")
    if truthy(meta.get("DISCUSSIONS_TRUNCATED")):
        notes.append("기존 코멘트를 전부 가져오지 못했다 (페이지네이션 미완료). "
                     "중복 지적이 섞일 수 있다.")
    if truthy(meta.get("DIRTY")):
        notes.append("커밋되지 않은 변경이 있다. 리뷰는 커밋된 내용 기준이다.")
    if meta.get("FETCH_OK") == "0":
        notes.append("기준 브랜치 fetch 에 실패해 로컬 참조로 비교했다. 기준이 오래됐을 수 있다.")
    if truthy(meta.get("PATCH_OVERSIZE")):
        notes.append("diff 가 커서(%s bytes) 일부 판단이 요약에 의존할 수 있다."
                     % meta.get("PATCH_BYTES", "?"))
    if meta.get("PR_STATE") in ("merged", "closed"):
        notes.append("PR 상태가 `%s` 다 — 사후 리뷰다." % meta["PR_STATE"])

    if not notes:
        return []
    out = ["> **주의**", ">"]
    for note in notes:
        out.append("> - %s" % note)
    out.append("")
    return out


def adr_readme_exists(meta):
    root = meta.get("READ_ROOT", "")
    return bool(root) and os.path.exists(os.path.join(root, "docs", "adr", "README.md"))


def build_adr_section(meta, data):
    adr = data.get("adr")
    if not isinstance(adr, dict) or not adr:
        if adr_readme_exists(meta):
            warn("저장소에 docs/adr/README.md 가 있는데 findings.json 에 adr 판정이 없습니다.")
            return ["## ADR 판정", "",
                    "> **주의** 저장소에 `docs/adr/README.md` 가 있는데 판정이 없다. "
                    "리뷰어가 ADR 판정을 건너뛰었다.", ""]
        return []

    out = ["## ADR 판정", ""]
    out.append("- 판정: %s" % (adr.get("verdict") or "(없음)"))
    related = adr.get("related") or []
    if isinstance(related, list) and related:
        items = []
        for r in related:
            if isinstance(r, dict):
                items.append("`%s` (%s)" % (r.get("path", "?"), r.get("relation", "?")))
            else:
                items.append(str(r))
        out.append("- 관련 ADR: %s" % ", ".join(items))
    else:
        out.append("- 관련 ADR: 없음")
    out.append("- 근거: %s" % (str(adr.get("basis") or "(없음)").strip()))
    out.append("- ADR 동반: %s" % (adr.get("accompanied") or "(없음)"))
    if adr.get("review_note"):
        out.append("- 검증 메모: %s" % str(adr["review_note"]).strip())
    out.append("")
    return out


def append_report(lines, path, heading):
    if not os.path.exists(path):
        return
    with open(path, "r", encoding="utf-8", errors="replace") as fh:
        body = fh.read().strip()
    if not body:
        return
    lines.append("---")
    lines.append("")
    lines.append("## %s" % heading)
    lines.append("")
    lines.append(body)
    lines.append("")


def main():
    parser = argparse.ArgumentParser(add_help=True)
    parser.add_argument("--findings", default="_workspace/findings.json")
    parser.add_argument("--meta", default="_workspace/review-meta.env")
    parser.add_argument("--out", default=None,
                        help="기본값은 review-meta.env 의 REVIEW_FILE")
    parser.add_argument("--stdout", action="store_true",
                        help="파일에 쓰지 않고 표준출력으로")
    args = parser.parse_args()

    meta = read_meta(args.meta)
    if not meta:
        warn("%s 를 읽지 못했습니다. 헤더 정보가 비어 있게 됩니다." % args.meta)

    if not os.path.exists(args.findings):
        die("%s 가 없습니다. finding-verifier 가 아직 실행되지 않았습니다." % args.findings)
    try:
        with open(args.findings, "r", encoding="utf-8") as fh:
            data = json.load(fh)
    except ValueError as exc:
        die("%s 파싱 실패: %s" % (args.findings, exc))

    if not isinstance(data, dict):
        die("%s 최상위가 객체가 아닙니다." % args.findings)

    findings = data.get("findings") or []
    if not isinstance(findings, list):
        die("findings 가 배열이 아닙니다.")

    # head_sha 불일치 → 리뷰가 다른 커밋을 본 것이다. 조용히 넘기면 안 된다.
    meta_head = meta.get("HEAD_SHA", "")
    data_head = str(data.get("head_sha") or "")
    if meta_head and data_head and not (
        meta_head.startswith(data_head) or data_head.startswith(meta_head)
    ):
        warn("findings.json 의 head_sha(%s) 와 메타의 HEAD_SHA(%s) 가 다릅니다. "
             "리뷰가 다른 커밋을 대상으로 했을 수 있습니다." % (data_head[:12], meta_head[:12]))

    diff_findings = [f for f in findings if (f.get("scope") or "diff") != "context"]
    ctx_findings = [f for f in findings if (f.get("scope") or "diff") == "context"]
    diff_findings.sort(key=sev_key)
    ctx_findings.sort(key=sev_key)

    lines = build_header(meta, data)
    lines.extend(build_warnings(meta))

    lines.append("- 변경분 지적: %s" % severity_distribution(diff_findings))
    if ctx_findings:
        lines.append("- 변경분 밖 참고: %s" % severity_distribution(ctx_findings))
    lines.append("")

    if data.get("summary"):
        lines.append("## 변경 요약")
        lines.append("")
        lines.append(str(data["summary"]).strip())
        lines.append("")

    lines.append("## 지적 사항")
    lines.append("")
    if diff_findings:
        for i, finding in enumerate(diff_findings, 1):
            lines.append(render_finding(finding, i))
    else:
        lines.append("확정된 지적이 없다.")
        lines.append("")

    if ctx_findings:
        lines.append("## 참고 (변경분 밖)")
        lines.append("")
        lines.append("이 PR 의 수정 대상이 아니다. 별건으로 다룬다.")
        lines.append("")
        for i, finding in enumerate(ctx_findings, 1):
            lines.append(render_finding(finding, i))

    lines.extend(build_adr_section(meta, data))

    if data.get("closing"):
        lines.append("## 총평")
        lines.append("")
        lines.append(str(data["closing"]).strip())
        lines.append("")

    workspace = os.path.dirname(args.findings) or "_workspace"
    append_report(lines, os.path.join(workspace, "verify-log.md"), "검증 로그 (기각·강등)")
    append_report(lines, os.path.join(workspace, "verify-findings-note.md"),
                  "검증 중 발견한 별건 (지적으로 확정되지 않음)")
    append_report(lines, os.path.join(workspace, "fix-report.md"), "수정 결과")
    append_report(lines, os.path.join(workspace, "verify-report.md"), "수정 검증")

    text = "\n".join(lines).rstrip("\n") + "\n"

    if args.stdout:
        sys.stdout.write(text)
        return

    out_path = args.out or meta.get("REVIEW_FILE")
    if not out_path:
        die("출력 경로를 알 수 없습니다. --out 을 주거나 메타에 REVIEW_FILE 을 두세요.")
    parent = os.path.dirname(out_path)
    if parent:
        try:
            os.makedirs(parent)
        except OSError:
            pass
    with open(out_path, "w", encoding="utf-8") as fh:
        fh.write(text)
    print("[render-review] 작성: %s (지적 %d건, 참고 %d건)"
          % (out_path, len(diff_findings), len(ctx_findings)), file=sys.stderr)


if __name__ == "__main__":
    main()
