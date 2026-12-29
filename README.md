# NFC 리뷰 카드 서버

테이블의 NFC 카드를 태그한 손님을 네이버 리뷰로 보내고, 어느 테이블에서 언제 태그했는지 보여주는 서비스입니다.

- **개인 프로젝트** (기획, 개발 전체)
- **기술**: Java 21, Spring Boot 4.1, Spring Data JPA, Spring Security, MySQL 8, Flyway, Thymeleaf, Docker, GitHub Actions

## 왜 만들었나

홀서빙 아르바이트를 하던 가게는 조명이 어두워 손님이 QR 코드를 찍기 어려웠습니다. 카메라 없이 폰만 대면 리뷰 페이지가 열리도록 NFC 카드를 만들었고, 카드를 어디에 두면 좋을지 알기 위해 태그 기록 서버를 붙였습니다.

## 지금은 서버 없이 운영합니다

서버로 방문 수와 전환율을 보면서 리뷰 혜택을 바꿔 봤지만 눈에 띄는 차이가 없었습니다. 매장 한 곳에는 통계보다 관리할 것이 없는 편이 낫다고 판단해, 실제 매장은 정적 페이지로 바꿔 운영하고 있습니다.

이 저장소는 그 전까지 만든 서버입니다. 매장이 늘어 카드별 관리가 필요해지면 다시 쓸 수 있게 테스트와 배포 설정을 유지합니다.

## 동작 흐름

```mermaid
flowchart LR
    P[손님 폰] -- NFC 태그 --> T["/t/{code}<br/>TAP 기록"]
    T -- DIRECT 모드 --> N[네이버 리뷰]
    T -- CUSTOM 모드 --> L[가게 홈페이지]
    L -- 리뷰 버튼 --> G["/go/{code}<br/>CLICK 기록"]
    G --> N
    A[관리자] --> M["/admin<br/>가게·카드 관리, 통계"]
```

- **DIRECT**: 태그하면 바로 네이버 리뷰로 이동합니다. 태그와 클릭 수가 항상 같아 전환율은 보여주지 않습니다.
- **CUSTOM**: 가게 홈페이지를 거쳐 리뷰로 이동합니다. 태그한 손님 중 몇 명이 리뷰 버튼을 눌렀는지 알 수 있습니다.

관리자 화면에서는 가게와 카드 관리, 일별·카드별 통계, 요일×시간 히트맵, CSV 내보내기를 제공합니다.

## 어려웠던 문제

### 1. 서버에 문제가 생겨도 손님은 리뷰 페이지로 가야 한다

기록은 손님에게 중요하지 않습니다. 그래서 기록 저장을 별도 트랜잭션으로 분리하고, 실패해도 이동은 계속되게 했습니다. DB가 멈추면 마지막으로 성공한 조회 결과로 손님을 보내고, 오래 기다리지 않도록 커넥션 타임아웃을 3초로 줄였습니다.

→ [`TapService`](src/main/java/com/dohun/nfcreview/service/TapService.java), [`TapServiceTest`](src/test/java/com/dohun/nfcreview/service/TapServiceTest.java)

### 2. 클릭은 기록되는데 손님은 빈 화면을 본다

리뷰 주소에 한글이 있으면 Tomcat이 `Location` 헤더를 지웁니다. 손님은 빈 화면에 멈추는데 통계에는 정상 클릭으로 남아 알아채기 어려웠습니다. 이동 직전에 주소로 쓸 수 없는 글자만 퍼센트 인코딩해 해결했습니다.

→ [`RedirectUrls`](src/main/java/com/dohun/nfcreview/controller/RedirectUrls.java)

### 3. 환경변수를 빠뜨리면 비밀번호가 `${ADMIN_PASSWORD}`가 된다

스프링은 찾지 못한 `${ADMIN_PASSWORD}`를 글자 그대로 넣고 실행됩니다. 공개 저장소를 본 사람이면 누구나 로그인할 수 있는 상태입니다. 값이 없으면 빈 값이 되게 하고, 빈 값이면 앱이 켜지지 않게 막았습니다.

→ [`AppProperties`](src/main/java/com/dohun/nfcreview/config/AppProperties.java)

## 그 밖의 설계 결정

| 결정 | 이유 |
| --- | --- |
| 시각은 UTC로 저장하고 한국 날짜로 집계 | 서버 시간대가 바뀌어도 통계가 같음 |
| 스키마는 Flyway가 만들고 Hibernate는 검사만 함 | 테이블과 엔티티가 어긋나면 실행 단계에서 바로 드러남 |
| 카드 코드는 `SecureRandom` 8자리 | 주소를 추측해 통계를 부풀리는 것을 막음 |
| 링크 미리보기와 검색 로봇은 기록에서 제외 | 네이버·카카오톡 앱으로 들어온 실제 손님은 빠지지 않게 테스트로 고정 |
| 기록 삭제는 쿼리 한 번으로 처리 | 메서드 이름으로 만든 삭제는 기록을 하나씩 지워 느려짐 |

## 실행

Docker만 있으면 됩니다.

```bash
docker compose up --build
```

http://localhost:8080/admin 에 `admin` / `admin1234`로 로그인합니다. 이 계정은 `compose.yaml`에만 있는 로컬용입니다.

Docker 없이 앱만 실행하려면 MySQL과 `ADMIN_PASSWORD`(8자 이상)가 필요합니다.

```cmd
docker compose up -d db
set ADMIN_PASSWORD=원하는비밀번호
gradlew.bat bootRun
```

## 테스트

테스트 25개가 있습니다. 통합 테스트는 실제 MySQL을 사용합니다.

```cmd
docker compose up -d db
gradlew.bat test
```

## 배포 구성

`deploy/compose.yaml`은 Caddy(HTTPS) → Spring Boot → MySQL 구성입니다. 앱과 DB 포트는 외부에 열지 않고, 비밀값은 서버의 `.env`로만 넣습니다. DB 백업은 `deploy/backup.sh`를 cron에 등록해 사용합니다.

`main`에 올리면 GitHub Actions가 테스트를 돌리고, 통과했을 때만 이미지를 만듭니다. 서버 반영 단계는 지금 서버를 운영하지 않아 꺼 두었고, 저장소 변수 `DEPLOY_ENABLED`를 `true`로 바꾸면 다시 켜집니다.

## 한계

- 실제로 리뷰를 썼는지는 네이버에서만 알 수 있어 버튼 클릭까지만 기록합니다.
- 관리자 계정이 하나라서 사장님마다 계정을 나눠 줄 수 없습니다.
- 로그인 시도 횟수 제한이 없습니다.
