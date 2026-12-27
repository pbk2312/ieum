# 0008. React 와 Vite 로 프론트엔드 구성

- 상태: 채택
- 날짜: 2026-12-27

## 배경

로그인 API 의 쿠키, CORS, 재발급 동작은 실제 브라우저 프론트엔드와 맞춰 확인해야 한다. 저장소에는 프론트엔드가 없었다.

## 결정

- React, TypeScript, Vite 로 SPA 를 만들어 이 저장소의 `frontend/` 에 둔다.
- 개발 서버는 3000 포트를 써야 한다. 백엔드 CORS 가 `LOGIN_REDIRECT_URI` 의 Origin 만 허용한다.
- Access Token 은 메모리에만 두어야 한다.
- 재발급과 로그아웃은 탭 사이를 포함해 한 번에 하나만 보내야 한다. Web Locks 로 순서를 세운다.

## 대안

- Next.js: 로그인 화면에 필요한 것보다 기능이 많아 택하지 않았다.
- 도구 없는 HTML 과 JavaScript: 이후 화면을 늘릴 때 다시 만들어야 해서 택하지 않았다.
- 별도 저장소: API 변경과 화면 변경을 한 PR 에서 보기 위해 택하지 않았다.

## 결과

- CI 와 Dependabot 이 Node 의존성도 관리한다.
- Web Locks 를 지원하는 브라우저가 필요하다. `localhost` 와 https 에서만 동작한다.
- 운영 배포 방식은 정하지 않았다.

## 코드 위치

- `frontend/**`
- `.github/workflows/ci.yml`
