import Observation
import SwiftUI

@MainActor
@Observable
final class AskViewModel {
    struct Turn: Identifiable, Equatable {
        let id = UUID()
        let question: String
        let answer: String
        let failed: Bool
    }

    static let suggestions = [
        "Which project will run out of budget first?",
        "What did we spend on materials last month?",
        "Who are our top three vendors by spend?",
        "What is waiting for approval and how much is it?",
    ]

    var question = ""
    private(set) var turns: [Turn] = []
    private(set) var isAsking = false
    private let service: SpendService

    init(service: SpendService) { self.service = service }

    func ask(_ text: String? = nil) async {
        let q = (text ?? question).trimmingCharacters(in: .whitespacesAndNewlines)
        guard !q.isEmpty, q.count <= 500, !isAsking else { return }
        question = ""
        isAsking = true
        defer { isAsking = false }
        do {
            turns.append(Turn(question: q, answer: try await service.ask(q), failed: false))
        } catch {
            turns.append(Turn(question: q, answer: error.localizedDescription, failed: true))
        }
    }
}

struct AskScreen: View {
    @Environment(\.spendService) private var service
    @State private var model: AskViewModel?

    var body: some View {
        NavigationStack {
            Group {
                if let model { content(model) } else { ProgressView() }
            }
            .navigationTitle("Ask")
        }
        .onAppear { if model == nil { model = AskViewModel(service: service) } }
    }

    @ViewBuilder
    private func content(_ model: AskViewModel) -> some View {
        @Bindable var model = model
        VStack(spacing: 0) {
            ScrollViewReader { proxy in
                ScrollView {
                    VStack(alignment: .leading, spacing: 14) {
                        Text("Answers come only from your company's projects and expenses, with the figures used.")
                            .font(.footnote).foregroundStyle(.secondary)
                        if model.turns.isEmpty {
                            ForEach(AskViewModel.suggestions, id: \.self) { s in
                                Button(s) { Task { await model.ask(s) } }
                                    .buttonStyle(.bordered)
                                    .disabled(model.isAsking)
                            }
                        }
                        ForEach(model.turns) { turn in
                            VStack(alignment: .leading, spacing: 8) {
                                Text(turn.question)
                                    .padding(12)
                                    .background(Theme.ink, in: RoundedRectangle(cornerRadius: 12))
                                    .foregroundStyle(.white)
                                    .frame(maxWidth: .infinity, alignment: .trailing)
                                Text(turn.answer)
                                    .padding(12)
                                    .background(.background, in: RoundedRectangle(cornerRadius: 12))
                                    .foregroundStyle(turn.failed ? Theme.danger : .primary)
                            }
                            .id(turn.id)
                        }
                        if model.isAsking { ProgressView().frame(maxWidth: .infinity) }
                    }
                    .padding()
                }
                .onChange(of: model.turns) { _, turns in
                    if let last = turns.last { withAnimation { proxy.scrollTo(last.id, anchor: .bottom) } }
                }
            }
            .background(Theme.paper)
            HStack {
                TextField("Ask about budgets, vendors or projects", text: $model.question, axis: .vertical)
                    .textFieldStyle(.roundedBorder)
                    .lineLimit(1...4)
                    .onSubmit { Task { await model.ask() } }
                Button { Task { await model.ask() } } label: { Image(systemName: "arrow.up.circle.fill").font(.title2) }
                    .disabled(model.isAsking || model.question.trimmingCharacters(in: .whitespaces).isEmpty)
                    .accessibilityLabel("Ask")
            }
            .padding()
            .background(.bar)
        }
    }
}
