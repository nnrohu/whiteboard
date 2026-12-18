#!/usr/bin/env bash
# Sets up the tools every coding agent needs (AGENTS.md, "Before you change anything", step 4):
#   1. Android CLI  - `android docs search|fetch` for official docs, SDK management
#   2. Android skills - step-by-step Android procedures, kept at their latest version
#
# Usage:
#   scripts/setup-agent-tools.sh           install or update everything
#   scripts/setup-agent-tools.sh --check   report only; install nothing (for agents without install rights)
#
# Exit codes: 0 = ready, 1 = something is missing or outdated and could not be fixed.
# If this fails and you cannot fix it, say so in your PR instead of guessing (AGENTS.md).
#
# Official sources:
#   https://developer.android.com/tools/agents/android-cli
#   https://developer.android.com/tools/agents/android-skills

set -euo pipefail

CHECK_ONLY=false
case "${1:-}" in
  --check) CHECK_ONLY=true ;;
  "") ;;
  -h | --help)
    sed -n '2,15p' "$0" | sed 's/^# \{0,1\}//'
    exit 0
    ;;
  *)
    echo "Unknown option: $1 (use --check or --help)" >&2
    exit 2
    ;;
esac

problems=0
info() { printf '\033[1;34m==>\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33mWARN:\033[0m %s\n' "$*" >&2; }
fail() {
  printf '\033[1;31mMISSING:\033[0m %s\n' "$*" >&2
  problems=$((problems + 1))
}

# Official installer for this OS and CPU (from the android-cli skill).
installer_url() {
  local os arch
  os="$(uname -s)"
  arch="$(uname -m)"
  case "$os/$arch" in
    Darwin/arm64) echo "https://dl.google.com/android/cli/latest/darwin_arm64/install.sh" ;;
    Darwin/x86_64) echo "https://dl.google.com/android/cli/latest/darwin_x86_64/install.sh" ;;
    Linux/x86_64) echo "https://dl.google.com/android/cli/latest/linux_x86_64/install.sh" ;;
    Linux/aarch64 | Linux/arm64) echo "https://dl.google.com/android/cli/latest/linux_arm64/install.sh" ;;
    *) return 1 ;;
  esac
}

# --- 1. Android CLI ---------------------------------------------------------------------------
info "Android CLI"
if ! command -v android >/dev/null 2>&1; then
  if $CHECK_ONLY; then
    fail "Android CLI is not installed. Ask the user to run scripts/setup-agent-tools.sh."
  elif url="$(installer_url)"; then
    info "Installing Android CLI from $url"
    curl -fsSL "$url" | bash
    # The installer puts `android` in ~/.local/bin by default.
    export PATH="$HOME/.local/bin:$PATH"
    if command -v android >/dev/null 2>&1; then
      android init
    else
      fail "Android CLI install finished but 'android' is not on PATH. Add ~/.local/bin to PATH."
    fi
  else
    fail "No Android CLI build for $(uname -s)/$(uname -m). See https://developer.android.com/tools/agents/android-cli"
  fi
fi

if command -v android >/dev/null 2>&1; then
  version_output="$(android --version 2>&1 || true)"
  if grep -qi "new version" <<<"$version_output"; then
    if $CHECK_ONLY; then
      fail "A newer Android CLI is available. Ask the user to run 'android update'."
    else
      info "Updating Android CLI"
      android update
    fi
  fi
  info "Android CLI $(android --version 2>/dev/null | tail -n 1)"
fi

# --- 2. Android skills ------------------------------------------------------------------------
# Skills are installed per user (not into this repo) for every agent the CLI detects.
info "Android skills"
if command -v android >/dev/null 2>&1; then
  if $CHECK_ONLY; then
    skills=$(android skills list --agent=claude-code,codex,github-copilot 2>/dev/null | grep -E '^[a-z0-9-]+$' || true)
    if [[ -n "$skills" ]]; then
      printf '%s\n' "$skills"
    else
      fail "No Android skills installed. Run scripts/setup-agent-tools.sh without --check."
    fi
    warn "--check cannot tell whether installed skills are current; run without --check, or ask the user to."
  else
    android skills add --all
    # Pulls the latest version of every installed skill from the official repository.
    android skills update --all
  fi
fi

# --- 3. Other skills --------------------------------------------------------------------------
# Skills from other sources can't be checked automatically. AGENTS.md step 5 still applies:
# compare each with its official source and never follow one you know is outdated.
warn "Check any non-Android skills against their official source (AGENTS.md, step 5)."

if ((problems > 0)); then
  echo
  printf '\033[1;31m%s problem(s) above.\033[0m If you cannot fix them, say so in your PR.\n' "$problems" >&2
  exit 1
fi
info "Agent tools are ready."
