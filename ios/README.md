# SiteSpend for iOS

Native SwiftUI client for the [SiteSpend](../README.md) API. Site managers photograph receipts on site and AI fills in the expense; finance reviews the approval queue and each project's budget runway from their phone.

## Architecture

```mermaid
flowchart TB
    subgraph Views [SwiftUI views]
        A[AuthFlow] --- O[Overview] --- P[Projects] --- E[Expenses] --- R[Approvals] --- K[Ask]
    end
    subgraph VM ["@Observable view models (MainActor)"]
        AVM[AuthViewModel] --- OVM[OverviewViewModel] --- NVM[NewExpenseViewModel] --- RVM[ApprovalsViewModel] --- KVM[AskViewModel]
    end
    Views --> VM
    VM --> S[SpendService protocol]
    S -->|live| L[LiveSpendService]
    S -->|tests, previews| M[Mock / Preview services]
    L --> C[HTTPAPIClient: typed Endpoint&lt;T&gt;, async/await]
    C --> API[(SiteSpend API on AWS)]
    SS[SessionStore] --> KC[(Keychain)]
    SS --> TB[TokenBox] --> C
```

| Concern | Choice | Why |
| --- | --- | --- |
| UI | SwiftUI, iOS 17+, Swift Charts | Native look, accessibility and Dynamic Type for free |
| State | MVVM with `@Observable` view models on the main actor | Views stay declarative; logic is unit-testable without UI |
| Dependencies | `SpendService` protocol injected through the SwiftUI environment, built once in `AppEnvironment` (composition root) | Tests and previews swap the backend without touching views |
| Networking | `Endpoint<Response>` values turned into `URLRequest`s by a pure function, sent with async/await | Every request is checked by the compiler and testable without a network |
| Errors | `APIError` keeps the server's message ("would exceed the budget by 50.00") and field errors | People see why, not "error 409" |
| Sessions | Token in the Keychain (`AfterFirstUnlockThisDeviceOnly`), never UserDefaults; a 401 anywhere signs out | Security and a single source of truth |
| Navigation | `NavigationStack` with a typed `Route` enum | Destinations checked at compile time |
| Receipts | Camera, photo library or PDF; photos resized to 2000 px JPEG before upload | Fast on site connections, still readable for AI |
| AI fields | Extracted values only fill empty fields; the person confirms before submitting | AI assists, never overwrites |

## Run it

Needs Xcode 16 or newer and [XcodeGen](https://github.com/yonaskolb/XcodeGen) (`brew install xcodegen`).

```bash
cd ios
xcodegen generate
open SiteSpend.xcodeproj
```

Pick an iPhone simulator and run. Sign in with the demo accounts (`finance@sitespend.dev` or `manager@sitespend.dev`, password `demo1234`) or create a company. The API address is `SiteSpendAPIBaseURL` in `SiteSpend/Resources/Info.plist`.

Tests: `./scripts/ci-test.sh` or press Cmd+U in Xcode. CI runs them on GitHub's macOS runners for every push.

## App Store checklist

- [x] In-app account deletion (Account, then Delete my account), required by guideline 5.1.1(v)
- [x] Privacy manifest (`PrivacyInfo.xcprivacy`): name, email and receipt photos collected for app functionality only; no tracking
- [x] Camera purpose string; photo library uses the system picker, so no library permission is needed
- [x] `ITSAppUsesNonExemptEncryption = NO` (HTTPS only)
- [x] Demo accounts for App Review
- [ ] Set your Apple Developer team in Xcode (Signing & Capabilities) and a unique bundle ID if `dev.alfawakhry.sitespend` is taken
- [ ] App Store Connect: create the app, privacy "nutrition label" matching the manifest, privacy policy URL, screenshots (6.9" and 6.5")
- [ ] Product, then Archive, then Distribute to App Store Connect; test through TestFlight first
