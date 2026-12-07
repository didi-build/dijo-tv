#!/usr/bin/env bash
# The version a release publishes, as GitHub Actions outputs (tag=, version=, prerelease=).
#   release-version.sh tag <tag>          the version a pushed tag names (vX.Y.Z or vX.Y.Z-label)
#   release-version.sh next [<tag>...]    the next patch after the highest full release among the tags
# Pre-release tags (with a -label) never count, so v1.0.1-rc1 doesn't use up 1.0.1.
set -euo pipefail
pattern='^v([0-9]{1,3})\.([0-9]{1,3})\.([0-9]{1,3})(-[0-9A-Za-z.]+)?$'

case "${1:-}" in
  tag)
    tag="${2:?tag missing}"
    if [[ ! "$tag" =~ $pattern ]]; then echo "::error::Tag $tag is not vX.Y.Z or vX.Y.Z-label" >&2; exit 1; fi
    version="${BASH_REMATCH[1]}.${BASH_REMATCH[2]}.${BASH_REMATCH[3]}"
    prerelease=false; [[ -n "${BASH_REMATCH[4]}" ]] && prerelease=true
    ;;
  next)
    shift
    best=-1; major=1; minor=0; patch=-1
    for t in "$@"; do
      [[ "$t" =~ $pattern ]] || continue
      [[ -z "${BASH_REMATCH[4]}" ]] || continue
      code=$(( 10#${BASH_REMATCH[1]} * 1000000 + 10#${BASH_REMATCH[2]} * 1000 + 10#${BASH_REMATCH[3]} ))
      if (( code > best )); then best=$code; major=$((10#${BASH_REMATCH[1]})); minor=$((10#${BASH_REMATCH[2]})); patch=$((10#${BASH_REMATCH[3]})); fi
    done
    patch=$((patch + 1))
    if (( patch > 999 )); then echo "::error::Patch would pass 999: tag a new minor version (vX.Y+1.0) by hand" >&2; exit 1; fi
    version="$major.$minor.$patch"
    tag="v$version"
    prerelease=false
    ;;
  *) echo "usage: release-version.sh tag <tag> | next [<tag>...]" >&2; exit 2 ;;
esac
echo "tag=$tag"
echo "version=$version"
echo "prerelease=$prerelease"
