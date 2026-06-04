# Contributing — IDS group workflow

This is a group project. Keep `main` green and reviewable.

## Branching
- `main` — always builds and passes tests. No direct pushes for features.
- Feature branches: `feature/<short-name>`, fixes: `fix/<short-name>`.
- Open a Pull Request into `main`; at least one teammate reviews before merge.

## Commit messages (Conventional Commits)
```
<type>(<scope>): <summary>

feat(ai): add linear-trend prediction to local engine
fix(api): return 400 on missing temperature
docs(readme): add run instructions
test(flow): cover danger-alert path
chore(ci): add maven verify workflow
```
Types: `feat`, `fix`, `docs`, `test`, `refactor`, `chore`, `build`.

## Before you push
```bash
./mvnw test          # unit + web-slice + Testcontainers integration (Docker required)
```
- Do not commit secrets. Real config goes in `.env` (git-ignored); update `.env.example`
  when you add a new variable.
- Keep layers clean: controllers → services → repositories. Entities never leave the
  service layer — map to DTOs.

## Project layout
See [README.md](README.md) for the architecture and package responsibilities.
