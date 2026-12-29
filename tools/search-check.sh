#!/usr/bin/env bash
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
#
# Tries the parts of the search that are plain Java, on this computer: the sums (Calc), the
# measures (Units), the questions about days and hours (When) and the verbs (Verbs), and the
# rules by words of the Hub (WordRule) and the times it gives to what comes (Times), against a
# table of cases in tools/search-check/Checks.java. The examples that the search's help shows are
# tried too, in every language: what the help says to type has to work. No phone, no emulator, no
# library: javac and java.
set -eu
P="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
S="$P/app/src/main/java/io/github/giannoccarol/mora10/search"
OUT="$(mktemp -d)"
trap 'rm -r "$OUT"' EXIT
javac -nowarn -d "$OUT" "$S/Calc.java" "$S/Units.java" "$S/When.java" "$S/Letters.java" "$S/Verbs.java" \
  "$S/../hub/WordRule.java" "$S/../hub/Times.java" \
  "$P/tools/search-check/Checks.java"
java -cp "$OUT" Checks "$P/app/src/main/res"
