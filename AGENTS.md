# Repository Instructions

## Branch policy — mandatory

- The only default source of truth and publication target is GitHub `origin/main`.
- Do not create, continue, or publish to another branch unless the user explicitly names that branch in the current request.
- The local branch `android/mapa-unido-finales` is legacy. It is not `main`, is not an approved source of changes, and must not be used for builds or commits.
- At the start of repository work, verify the repository root and remote, fetch `origin/main`, and record its commit. Do not infer the source of truth from the current branch name or from another agent's summary.
- If the current checkout is not a clean checkout of the latest `origin/main`, do not edit it. Preserve its dirty and untracked files. Use a clean worktree detached at the verified `origin/main` commit; do not reset, clean, stash, rename, delete, or overwrite the existing checkout or its branches.
- Do not create a new branch to do this. A detached worktree at verified `origin/main` is acceptable; publish only with `git push origin HEAD:main` after confirming that `origin/main` has not advanced.
- Before committing, inspect the staged path list and ensure every path is within the user's requested scope. Never stage the whole repository by default.
- After pushing, verify `git ls-remote origin refs/heads/main` equals the commit just published.
- Give these rules to every delegated agent. Do not let a subagent choose its own branch or source checkout.

## Build and device policy

- Build from the absolute path of the verified `origin/main` checkout, never from Android Studio's previously selected project or a leftover build directory.
- Install the exact APK produced by that build using an explicit device serial.
- When build provenance matters, compare the installed package APK SHA-256 with the generated APK before reporting success.

## Existing workspaces

- The primary project folder may contain uncommitted work on a legacy branch. Preserve it. Do not treat that checkout as current merely because Codex starts there; use the clean `origin/main` worktree described above.
