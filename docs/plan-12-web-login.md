# 로그인 프론트엔드 (React + Vite, `frontend/`)

## Context
네이버 로그인 API 는 `dev` 에 머지됐다. 쿠키, CORS, 재발급 연동은 실제 프론트엔드와 맞춰 본 적이 없다. 최소 화면을 만들어 이 가정을 확인한다. 백엔드 코드는 바꾸지 않는다.

## 준비
- GitHub 이슈를 만든다: "로그인 프론트엔드". 브랜치는 `origin/dev` 에서 `feat/12-web-login`.
- 커밋하지 않은 `build.gradle.kts` 수정은 건드리지 않고, 커밋에 넣지 않는다.
- 계획을 `docs/plan-12-web-login.md` 에 저장한다.

## 화면
| 경로 | 내용 |
|---|---|
| `/` | 로그아웃 상태: "네이버로 로그인". 로그인 상태: 프로필, 닉네임 변경, 로그아웃 |
| `/login/callback` | `?error=` 안내(`cancelled`, `invalid_state`, `login_failed`). 성공하면 재발급 후 `/` 로 이동 |

화면이 두 개이므로 라우터 라이브러리를 넣지 않고 `location.pathname` 으로 나눈다.

## 파일 (`frontend/`)
- `create-vite` 의 `react-ts` 템플릿. `vite.config.ts` 는 `server.port: 3000`, `strictPort: true` (CORS 가 3000 만 허용한다).
- `src/api/auth.ts`: 재발급, 로그아웃, 인증 요청.
- `src/api/members.ts`: 회원 조회, 닉네임 변경. 응답은 `ApiResponse` (`success`, `data`, `error`) 형식이다.
- `src/App.tsx`, `src/pages/Home.tsx`, `src/pages/LoginCallback.tsx`.
- `.env.example`: `VITE_API_BASE_URL=http://localhost:8081`. 비밀값은 넣지 않는다.

## 지켜야 할 것 (README "로그인" 절)
- 로그인은 `fetch` 가 아니라 브라우저 이동으로 시작한다.
- Access Token 은 메모리에만 둔다.
- 재발급은 한 번에 하나만 보낸다. 탭 안에서는 진행 중인 Promise 를 공유하고, 탭 사이는 `navigator.locks` 로 순서를 세운다. React StrictMode 의 effect 이중 실행도 이것으로 막는다.
- 401 이면 재발급 후 한 번만 다시 시도한다.
- `GET /api/members/me` 는 없다. JWT 의 `sub` 를 읽어 `GET /api/members/{id}` 를 부른다.

## 저장소 설정
- `.gitignore`: `node_modules/`, `dist/`.
- `.github/workflows/ci.yml`: `web` 작업(`npm ci`, lint, test, build)을 추가하고 `ci-result` 의 `needs` 와 확인 조건에 넣는다. 액션은 기존처럼 SHA 로 고정한다.
- `.github/dependabot.yml`: `npm`, `/frontend`, `target-branch: dev`.
- `docs/adr/0008-react-vite-frontend.md` 와 ADR 목록. 새 프레임워크 도입은 ADR 대상이다. 검토하지 않은 대안은 쓰지 않는다.
- `README.md`: 프론트 실행 방법. "백엔드다" 라는 소개 문장도 고친다.

## 확인
- `npm run lint`, `npm test`, `npm run build`.
- Vitest: 동시 재발급이 요청 1번이 되는지, 401 재시도가 1번인지, `error` 값별 안내.
- `docker compose up -d` 와 `npm run dev` 를 띄우고 Playwright 로 로그아웃 상태 화면, `?error=` 화면, 콘솔 오류를 확인한다.
- `bash .claude/skills/ieum-check/check.sh` 에 새 위반이 없다.
- **사용자 작업:** 브라우저에서 실제 네이버 로그인, 새로고침 후 로그인 유지, 탭 2개, 닉네임 변경, 로그아웃.

## 범위 밖
- 탈퇴 화면, 모임 기능, 배포, 디자인 시스템.
- 커밋, 푸시, PR 생성은 확인을 마친 뒤 따로 요청받아 진행한다.
