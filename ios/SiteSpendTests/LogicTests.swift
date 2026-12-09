import XCTest
@testable import SiteSpend

final class RunwayTests: XCTestCase {
    private func forecast(_ risk: Risk, days: Int? = nil, date: String? = nil) -> Forecast {
        Forecast(risk: risk, burnPerDay: 0, daysLeft: days, runOutDate: date)
    }

    func testSplitsBudgetIntoApprovedAndPendingShares() {
        let r = Runway(budget: 1000, approved: 500, pending: 200, forecast: forecast(.ok))
        XCTAssertEqual(r.approvedFraction, 0.5, accuracy: 0.0001)
        XCTAssertEqual(r.pendingFraction, 0.2, accuracy: 0.0001)
        XCTAssertFalse(r.overflow)
    }

    func testNeverDrawsPastTheEndAndMarksOverflow() {
        let r = Runway(budget: 1000, approved: 900, pending: 300, forecast: forecast(.over))
        XCTAssertEqual(r.approvedFraction + r.pendingFraction, 1, accuracy: 0.0001)
        XCTAssertTrue(r.overflow)
        XCTAssertEqual(r.note, "Pending spend would break the budget")
    }

    func testStatesRunOutDateAndDaysLeft() {
        let r = Runway(budget: 1000, approved: 100, pending: 0, forecast: forecast(.high, days: 18, date: "2026-12-28"))
        XCTAssertEqual(r.note, "Runs out 28 Dec at current pace (18 days)")
    }

    func testExplainsWhenThereIsNoRecentSpend() {
        XCTAssertEqual(Runway(budget: 1000, approved: 0, pending: 0, forecast: forecast(.ok)).note,
                       "No approved spend in the last 30 days")
    }

    func testZeroBudgetDoesNotDivideByZero() {
        XCTAssertEqual(Runway(budget: 0, approved: 0, pending: 0, forecast: forecast(.ok)).approvedFraction, 0)
    }
}

final class FormatTests: XCTestCase {
    func testMoneyIsWholeEgyptianPounds() {
        XCTAssertTrue(Format.money(12400).contains("12,400"))
        XCTAssertTrue(Format.money(12400).contains("EGP"))
    }

    func testShortMoney() {
        XCTAssertEqual(Format.moneyShort(250_000), "EGP 250K")
        XCTAssertEqual(Format.moneyShort(1_500_000), "EGP 1.5M")
    }

    func testDatesRoundTripAsUTCDays() {
        let date = Format.date(fromDay: "2026-12-08")!
        XCTAssertEqual(Format.day(date), "2026-12-08")
        XCTAssertEqual(Format.shortDate("2026-12-08"), "8 Dec")
        XCTAssertEqual(Format.monthName("2026-07"), "Jul")
    }

    func testRolesDecideWhatPeopleCanDo() {
        XCTAssertTrue(Role.finance.canReview)
        XCTAssertFalse(Role.finance.canLogSpend)
        XCTAssertFalse(Role.siteManager.canReview)
        XCTAssertTrue(Role.owner.canReview && Role.owner.canLogSpend)
    }

    func testDecodesTheApiExpenseShape() throws {
        let json = """
        {"id":3,"projectId":1,"projectName":"Tower","description":"Rebar","vendor":"Ezz Steel","category":"MATERIALS",
         "amount":12400.50,"expenseDate":"2026-12-02","status":"PENDING","submittedById":2,"submittedBy":"Omar",
         "reviewedBy":null,"reviewNote":null,"hasReceipt":true,"aiFlagLevel":"high","aiFlagReason":"Possible duplicate",
         "createdAt":"2026-12-02T10:00:00Z","reviewedAt":null}
        """
        let e = try JSONCoding.decoder.decode(Expense.self, from: Data(json.utf8))
        XCTAssertEqual(e.amount, Decimal(string: "12400.5"))
        XCTAssertEqual(e.reviewFlag, "Possible duplicate")
        XCTAssertTrue(e.isHighFlag)
    }
}
