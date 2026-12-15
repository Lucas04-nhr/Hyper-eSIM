#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Lucas04-nhr
# Prints the section of one version in CHANGELOG.md, without its heading: release_notes.sh 1.0.2
# Prints nothing when there is no such section.
set -euo pipefail

awk -v version="$1" '
  /^## / { found = ($2 == version); next }
  found && (started || NF) { started = 1; print }
' "$(dirname "$0")/../../CHANGELOG.md"
