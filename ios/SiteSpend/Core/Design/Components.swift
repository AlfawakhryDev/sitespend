import SwiftUI

/// Loading state shared by every screen's view model.
enum Loadable<Value> {
    case idle
    case loading
    case loaded(Value)
    case failed(String)

    var value: Value? {
        if case .loaded(let v) = self { return v }
        return nil
    }
}

/// The signature element: budget as a runway with 10% ticks, solid approved, hatched pending.
struct RunwayBar: View {
    let runway: Runway
    let risk: Risk

    var body: some View {
        GeometryReader { geo in
            let w = geo.size.width
            ZStack(alignment: .leading) {
                RoundedRectangle(cornerRadius: 3).fill(Color(uiColor: .secondarySystemBackground))
                HStack(spacing: 0) {
                    ForEach(1..<10) { _ in
                        Spacer()
                        Rectangle().fill(Color(uiColor: .separator)).frame(width: 1)
                    }
                    Spacer()
                }
                Rectangle()
                    .fill(risk.rank >= Risk.high.rank ? Theme.ink : Theme.steel)
                    .frame(width: w * runway.approvedFraction)
                Rectangle()
                    .fill(Theme.steelSoft)
                    .frame(width: w * runway.pendingFraction)
                    .offset(x: w * runway.approvedFraction)
                if runway.overflow {
                    Rectangle().fill(Theme.danger).frame(width: 5).frame(maxWidth: .infinity, alignment: .trailing)
                }
            }
            .clipShape(RoundedRectangle(cornerRadius: 3))
        }
        .frame(height: 18)
        .accessibilityElement()
        .accessibilityLabel("\(Int(runway.approvedFraction * 100)) percent approved, \(Int(runway.pendingFraction * 100)) percent awaiting review")
    }
}

struct RunwayRow: View {
    let project: ProjectSummary

    var body: some View {
        let runway = Runway(project: project)
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .firstTextBaseline) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(project.name).font(.headline)
                    Text([project.client, project.location].compactMap { $0 }.joined(separator: ", "))
                        .font(.caption).foregroundStyle(.secondary)
                }
                Spacer()
                RiskBadge(risk: project.forecast.risk)
            }
            RunwayBar(runway: runway, risk: project.forecast.risk)
            HStack {
                Text(runway.note)
                Spacer()
                Text("\(Format.moneyShort(project.remaining)) left")
            }
            .font(.caption)
            .foregroundStyle(.secondary)
        }
        .padding(.vertical, 6)
    }
}

struct RiskBadge: View {
    let risk: Risk
    var body: some View {
        HStack(spacing: 5) {
            RoundedRectangle(cornerRadius: 2).fill(Theme.riskColor(risk)).frame(width: 8, height: 8)
            Text(risk.title).font(.caption.weight(.semibold))
        }
        .foregroundStyle(risk.rank >= Risk.high.rank ? Theme.danger : .primary)
    }
}

struct StatusBadge: View {
    let status: ExpenseStatus
    var body: some View {
        Text(status.title)
            .font(.caption.weight(.semibold))
            .padding(.horizontal, 8).padding(.vertical, 3)
            .background(background, in: Capsule())
            .foregroundStyle(foreground)
    }
    private var background: Color {
        switch status {
        case .pending: Theme.safety.opacity(0.2)
        case .approved: Theme.ok.opacity(0.15)
        case .rejected: Theme.danger.opacity(0.12)
        }
    }
    private var foreground: Color {
        switch status {
        case .pending: Color(red: 0.48, green: 0.36, blue: 0)
        case .approved: Theme.ok
        case .rejected: Theme.danger
        }
    }
}

struct FlagBanner: View {
    let expense: Expense
    var body: some View {
        if let reason = expense.reviewFlag {
            HStack(alignment: .top, spacing: 8) {
                Image(systemName: expense.isHighFlag ? "exclamationmark.triangle.fill" : "sparkles")
                    .foregroundStyle(expense.isHighFlag ? Theme.danger : Theme.steel)
                Text(reason).font(.footnote)
            }
            .padding(10)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background((expense.isHighFlag ? Theme.danger : Theme.safety).opacity(0.12), in: RoundedRectangle(cornerRadius: 8))
        }
    }
}

struct ExpenseRow: View {
    let expense: Expense
    var showProject = true

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(alignment: .firstTextBaseline) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(expense.vendor ?? expense.description).font(.body.weight(.medium))
                    Text(subtitle).font(.caption).foregroundStyle(.secondary)
                }
                Spacer()
                VStack(alignment: .trailing, spacing: 4) {
                    Text(Format.money(expense.amount)).font(.body.monospacedDigit())
                    StatusBadge(status: expense.status)
                }
            }
            FlagBanner(expense: expense)
        }
        .padding(.vertical, 4)
    }

    private var subtitle: String {
        var parts = [Format.shortDate(expense.expenseDate)]
        if showProject { parts.append(expense.projectName) }
        if expense.vendor != nil { parts.append(expense.description) }
        return parts.joined(separator: ", ")
    }
}

struct ErrorState: View {
    let message: String
    let retry: () async -> Void
    var body: some View {
        ContentUnavailableView {
            Label("Couldn't load", systemImage: "wifi.exclamationmark")
        } description: {
            Text(message)
        } actions: {
            Button("Try again") { Task { await retry() } }
        }
    }
}
