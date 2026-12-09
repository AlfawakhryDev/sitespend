import XCTest
@testable import SiteSpend

@MainActor
final class SessionStoreTests: XCTestCase {
    func testPersistsAndRestoresTheSession() {
        let storage = InMemorySessionPersistence()
        let tokens = TokenBox()
        SessionStore(persistence: storage, tokens: tokens).signIn(Fixtures.session)

        let restoredTokens = TokenBox()
        let restored = SessionStore(persistence: storage, tokens: restoredTokens)
        XCTAssertEqual(restored.user, Fixtures.user)
        XCTAssertEqual(restoredTokens.value, "token-123")
    }

    func testSignOutClearsEverything() {
        let storage = InMemorySessionPersistence()
        let tokens = TokenBox()
        let store = SessionStore(persistence: storage, tokens: tokens)
        store.signIn(Fixtures.session)
        store.signOut()
        XCTAssertNil(store.session)
        XCTAssertNil(tokens.value)
        XCTAssertNil(storage.load())
    }
}

@MainActor
final class AuthViewModelTests: XCTestCase {
    func testSuccessfulSignInStartsASessionAndForgetsThePassword() async {
        let session = SessionStore(persistence: InMemorySessionPersistence(), tokens: TokenBox())
        let model = AuthViewModel(service: MockSpendService(), session: session)
        model.useDemo("finance@sitespend.dev")
        await model.submit()
        XCTAssertEqual(session.user, Fixtures.user)
        XCTAssertEqual(model.password, "")
        XCTAssertNil(model.error)
    }

    func testFailedSignInShowsTheServerMessage() async {
        let service = MockSpendService()
        service.loginResult = .failure(APIError.server(status: 401, message: "Invalid email or password", fieldErrors: [:]))
        let session = SessionStore(persistence: InMemorySessionPersistence(), tokens: TokenBox())
        let model = AuthViewModel(service: service, session: session)
        model.email = "x@y.dev"
        model.password = "nope"
        await model.submit()
        XCTAssertNil(session.user)
        XCTAssertEqual(model.error, "Invalid email or password")
    }

    func testSignUpNeedsTenCharacterPasswords() {
        let model = AuthViewModel(service: MockSpendService(),
                                  session: SessionStore(persistence: InMemorySessionPersistence(), tokens: TokenBox()))
        model.mode = .signUp
        model.company = "Acme"; model.name = "A"; model.email = "a@b.c"; model.password = "short"
        XCTAssertFalse(model.canSubmit)
        model.password = "long-enough-password"
        XCTAssertTrue(model.canSubmit)
    }
}

@MainActor
final class ApprovalsViewModelTests: XCTestCase {
    func testApprovingRemovesTheExpenseFromTheQueue() async {
        let service = MockSpendService()
        service.pending = [Fixtures.expense(id: 1, submittedBy: 2), Fixtures.expense(id: 2, submittedBy: 2)]
        let model = ApprovalsViewModel(service: service, currentUserId: 1)
        await model.load()
        await model.approve(service.pending[0])
        XCTAssertEqual(model.state.value?.map(\.id), [2])
    }

    func testBudgetRefusalStaysVisibleOnTheCard() async {
        let service = MockSpendService()
        service.pending = [Fixtures.expense(id: 1, submittedBy: 2)]
        service.approveError = APIError.server(status: 409, message: "Approving this expense would exceed the project budget by 50.00", fieldErrors: [:])
        let model = ApprovalsViewModel(service: service, currentUserId: 1)
        await model.load()
        await model.approve(service.pending[0])
        XCTAssertEqual(model.state.value?.count, 1)
        XCTAssertEqual(model.errors[1], "Approving this expense would exceed the project budget by 50.00")
    }

    func testRejectingNeedsAReason() async {
        let service = MockSpendService()
        service.pending = [Fixtures.expense(id: 1, submittedBy: 2)]
        let model = ApprovalsViewModel(service: service, currentUserId: 1)
        await model.load()
        await model.reject(service.pending[0])
        XCTAssertNotNil(model.errors[1])
        model.notes[1] = "No receipt attached"
        await model.reject(service.pending[0])
        XCTAssertEqual(service.rejectedNotes[1], "No receipt attached")
    }

    func testPeopleCannotReviewTheirOwnSpend() {
        let model = ApprovalsViewModel(service: MockSpendService(), currentUserId: 2)
        XCTAssertFalse(model.canReview(Fixtures.expense(id: 1, submittedBy: 2)))
        XCTAssertTrue(model.canReview(Fixtures.expense(id: 1, submittedBy: 3)))
    }

    func testCountsFlaggedExpenses() async {
        let service = MockSpendService()
        service.pending = [Fixtures.expense(id: 1, submittedBy: 2, flag: "high"), Fixtures.expense(id: 2, submittedBy: 2, flag: "none")]
        let model = ApprovalsViewModel(service: service, currentUserId: 1)
        await model.load()
        XCTAssertEqual(model.flaggedCount, 1)
    }
}

@MainActor
final class NewExpenseViewModelTests: XCTestCase {
    func testReceiptScanFillsOnlyEmptyFields() async {
        let service = MockSpendService()
        service.upload = .success(ReceiptUpload(receiptKey: "1/r.jpg", extracted: ExtractedReceipt(
            vendor: "Ezz Steel", amount: 13400, date: "2026-12-08", category: .materials, description: "Rebar 16mm"), aiMessage: nil))
        let model = NewExpenseViewModel(service: service, projects: [Fixtures.project])
        model.description = "Rebar for floor 12"
        await model.attachReceipt(Data([1]), fileName: "r.jpg", mimeType: "image/jpeg")

        XCTAssertEqual(model.scan, .filled)
        XCTAssertEqual(model.vendor, "Ezz Steel")
        XCTAssertEqual(model.amount, 13400)
        XCTAssertEqual(model.description, "Rebar for floor 12", "AI must not overwrite what the person typed")
        XCTAssertEqual(Format.day(model.date), "2026-12-08")
        XCTAssertEqual(model.receiptKey, "1/r.jpg")
    }

    func testPausedAiStillAttachesTheReceipt() async {
        let service = MockSpendService()
        service.upload = .success(ReceiptUpload(receiptKey: "1/r.jpg", extracted: nil, aiMessage: "AI features are paused"))
        let model = NewExpenseViewModel(service: service, projects: [Fixtures.project])
        await model.attachReceipt(Data([1]), fileName: "r.jpg", mimeType: "image/jpeg")
        XCTAssertEqual(model.scan, .attachedOnly("AI features are paused"))
        XCTAssertEqual(model.receiptKey, "1/r.jpg")
    }

    func testSubmitsTheExpenseWithItsReceipt() async {
        let service = MockSpendService()
        let model = NewExpenseViewModel(service: service, projects: [Fixtures.project])
        XCTAssertEqual(model.projectId, 5, "a single project is preselected")
        XCTAssertFalse(model.canSubmit)
        model.description = "Cement"
        model.amount = 400
        model.date = Format.date(fromDay: "2026-12-01")!
        XCTAssertTrue(model.canSubmit)

        let saved = await model.submit()
        XCTAssertTrue(saved)
        XCTAssertEqual(service.submitted.first?.0, 5)
        XCTAssertEqual(service.submitted.first?.1.expenseDate, "2026-12-01")
    }
}

@MainActor
final class AskViewModelTests: XCTestCase {
    func testKeepsQuestionAndAnswerTogether() async {
        let service = MockSpendService()
        service.answer = .success("Tower runs out first, around 28 Dec.")
        let model = AskViewModel(service: service)
        await model.ask("Which project runs out first?")
        XCTAssertEqual(model.turns.first?.question, "Which project runs out first?")
        XCTAssertEqual(model.turns.first?.answer, "Tower runs out first, around 28 Dec.")
        XCTAssertFalse(model.turns.first?.failed ?? true)
    }

    func testShowsWhyWhenAiIsUnavailable() async {
        let service = MockSpendService()
        service.answer = .failure(TestError(message: "AI features are paused for the rest of the month (budget reached)."))
        let model = AskViewModel(service: service)
        model.question = "How much did we spend?"
        await model.ask()
        XCTAssertEqual(model.turns.first?.failed, true)
        XCTAssertEqual(model.question, "")
    }

    func testIgnoresEmptyQuestions() async {
        let model = AskViewModel(service: MockSpendService())
        await model.ask("   ")
        XCTAssertTrue(model.turns.isEmpty)
    }
}
