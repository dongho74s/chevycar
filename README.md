# ChevyCar

쉐보레 트레일블레이저 차량 상태·원격 제어 앱 (Android WebView 래퍼).

- 잠금 / 잠금 해제 / 원격시동 버튼
- 문·후드·트렁크 열림 표시, 타이어 공기압, 라이트 빔 표시
- 연료·배터리·오일 수명·누적 주행 정보
- 지도 탭: 주행 경로 표시
- 기록 탭: 최근 변화와 로그 오류
- 설정 탭: 차량 설정 토글

현재 버전은 미리보기 시뮬레이션이며 실제 차량과 연결되어 있지 않습니다.
실연결은 콤마 명령 엔드포인트와 B1 펌웨어 검증 후 진행 예정입니다.

## 구조

- `assets/index.html` — 앱 화면 전체 (단일 HTML)
- `src/com/dongho74s/carrotcar/MainActivity.java` — WebView 액티비티
- `AndroidManifest.xml` — 앱 매니페스트 (minSdk 26, targetSdk 34)
- `res/mipmap-*/ic_launcher.png` — 앱 아이콘

서명키(keystore)는 저장소에 포함하지 않습니다.
