#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Lucas04-nhr
# Writes the data for the About section of the compat app into its assets, before Gradle builds it:
# - about.json: the repository, the commit, the build year and the contributors
# - avatars/<login>.png: each contributor's GitHub avatar
#
# Contributors are listed by commit count, as GitHub's contributors API returns them, except that
# the maintainer always comes first. Bot accounts are left out.
#
# Needs GH_TOKEN, GITHUB_REPOSITORY and GITHUB_SHA (set in GitHub Actions), gh, jq and curl.
set -euo pipefail

out="probe/app/src/main/assets/about"
fixed=(Lucas04-nhr)
# The original author is credited on the licenses page (and in NOTICE), not in this list
credited_elsewhere=(jabe1122)

rm -rf "$out"
mkdir -p "$out/avatars"
people="$(mktemp)"
trap 'rm -f "$people"' EXIT

repo="$(gh api "repos/$GITHUB_REPOSITORY")"
logins=("${fixed[@]}")
while read -r login; do
  skip=false
  for f in "${fixed[@]}" "${credited_elsewhere[@]}"; do
    [ "${login,,}" = "${f,,}" ] && skip=true
  done
  $skip || logins+=("$login")
done < <(gh api --paginate "repos/$GITHUB_REPOSITORY/contributors?per_page=100" \
  --jq '.[] | select(.type != "Bot") | .login')

for login in "${logins[@]}"; do
  if ! user="$(gh api "users/$login")"; then
    echo "::warning title=About page::Could not read the GitHub user $login; leaving it out."
    continue
  fi
  login="$(jq -r .login <<< "$user")"
  avatar="avatars/$login.png"
  # avatar_url already has a query string (?v=4)
  if ! curl -fsSL --retry 3 -o "$out/$avatar" "$(jq -r .avatar_url <<< "$user")&s=128"; then
    echo "::warning title=About page::Could not download the avatar of $login."
    rm -f "$out/$avatar"
    avatar=""
  fi
  jq -c --arg avatar "$avatar" \
    '{login, name: (.name // .login), url: .html_url, avatar: $avatar}' \
    <<< "$user" >> "$people"
done

jq -n --argjson repo "$repo" --arg commit "$GITHUB_SHA" --argjson year "$(date +%Y)" \
  --slurpfile people "$people" '{
    repository: $repo.full_name,
    url: $repo.html_url,
    commit: $commit,
    year: $year,
    contributors: $people
  }' > "$out/about.json"

jq -r '"\(.repository): \(.contributors | map(.login) | join(", "))"' "$out/about.json"
