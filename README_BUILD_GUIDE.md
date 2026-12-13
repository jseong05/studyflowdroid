# StudyMngr Android (Java + Room + Firebase + Foreground Timer) 가이드

- **패키지명**: `com.mlm.studymngr` (v1.1.0)
- **주요 기능**:
  - **로컬 우선(Local-First) Room DB**: Google 로그인 없이도 시간표, 타임어택, 퀘스트, 과목 통계가 즉시 저장됩니다.
  - **백그라운드 타이머(`StudyTimerService`)**: 앱을 내리거나 화면을 꺼도 상단 알림바에서 스톱워치/타임어택이 멈추지 않습니다.
  - **실시간 양방향 동기화(`addSnapshotListener`)**: 로그인 시 Firestore `users/{uid}`와 실시간으로 맞물립니다.
  - **계정 관리**: 설정 탭에서 언제든 Google 로그인, 로그아웃(로컬 전환), 계정 탈퇴 가능.

## GitHub Actions로 `.apk` 자동 빌드
1. 새 GitHub 저장소에 압축 해제한 전체 파일(`.github/workflows/android-build.yml` 포함)을 업로드합니다.
2. Firebase를 쓰려면 Firebase Console에서 `com.mlm.studymngr` 등록 후 `google-services.json`을 `app/google-services.json`에 올립니다.
3. **Actions → `Build StudyMngr Android APK` → Artifacts (`StudyMngr-Debug-APK`)**에서 `.apk`를 내려받아 설치합니다.
