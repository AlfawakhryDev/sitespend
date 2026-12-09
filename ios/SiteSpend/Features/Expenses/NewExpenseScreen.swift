import PhotosUI
import SwiftUI
import UniformTypeIdentifiers

struct NewExpenseScreen: View {
    let projects: [ProjectSummary]
    var defaultProjectId: Int?
    let onSaved: () -> Void

    @Environment(\.spendService) private var service
    @Environment(\.dismiss) private var dismiss
    @State private var model: NewExpenseViewModel?
    @State private var photoItem: PhotosPickerItem?
    @State private var showCamera = false
    @State private var showFiles = false

    var body: some View {
        NavigationStack {
            Group {
                if let model { form(model) } else { ProgressView() }
            }
            .navigationTitle("Log an expense")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Submit") {
                        Task {
                            if await model?.submit() == true {
                                onSaved()
                                dismiss()
                            }
                        }
                    }
                    .disabled(model?.canSubmit != true)
                }
            }
        }
        .onAppear {
            if model == nil {
                model = NewExpenseViewModel(service: service, projects: projects, defaultProjectId: defaultProjectId)
            }
        }
        .onChange(of: photoItem) { _, item in
            guard let item else { return }
            Task {
                if let data = try? await item.loadTransferable(type: Data.self), let jpeg = ReceiptImage.jpeg(from: data) {
                    await model?.attachReceipt(jpeg, fileName: "receipt.jpg", mimeType: "image/jpeg")
                }
                photoItem = nil
            }
        }
        .fullScreenCover(isPresented: $showCamera) {
            CameraPicker { image in
                if let jpeg = ReceiptImage.jpeg(from: image) {
                    Task { await model?.attachReceipt(jpeg, fileName: "receipt.jpg", mimeType: "image/jpeg") }
                }
            }
            .ignoresSafeArea()
        }
        .fileImporter(isPresented: $showFiles, allowedContentTypes: [.pdf]) { result in
            guard case .success(let url) = result else { return }
            let scoped = url.startAccessingSecurityScopedResource()
            defer { if scoped { url.stopAccessingSecurityScopedResource() } }
            if let data = try? Data(contentsOf: url) {
                Task { await model?.attachReceipt(data, fileName: url.lastPathComponent, mimeType: "application/pdf") }
            }
        }
    }

    @ViewBuilder
    private func form(_ model: NewExpenseViewModel) -> some View {
        @Bindable var model = model
        Form {
            Section {
                HStack {
                    if CameraPicker.isAvailable {
                        Button { showCamera = true } label: { Label("Camera", systemImage: "camera") }
                    }
                    PhotosPicker(selection: $photoItem, matching: .images) { Label("Photo", systemImage: "photo") }
                    Button { showFiles = true } label: { Label("PDF", systemImage: "doc") }
                }
                .buttonStyle(.bordered)
                .disabled(model.scan == .scanning)
                scanStatus(model.scan)
            } header: {
                Text("Receipt")
            } footer: {
                Text("Add a receipt and AI fills in the form. Check every field before you submit.")
            }

            Section {
                Picker("Project", selection: $model.projectId) {
                    Text("Choose a project").tag(Int?.none)
                    ForEach(model.projects) { Text($0.name).tag(Int?.some($0.id)) }
                }
                TextField("What was it for?", text: $model.description)
                if let e = model.fieldErrors["description"] { Text(e).font(.caption).foregroundStyle(Theme.danger) }
                TextField("Vendor", text: $model.vendor)
                Picker("Category", selection: $model.category) {
                    ForEach(ExpenseCategory.allCases) { Text($0.title).tag($0) }
                }
                TextField("Amount (EGP)", value: $model.amount, format: .number).keyboardType(.decimalPad)
                if let e = model.fieldErrors["amount"] { Text(e).font(.caption).foregroundStyle(Theme.danger) }
                DatePicker("Date", selection: $model.date, in: ...Date(), displayedComponents: .date)
            }

            if let error = model.error {
                Section { Text(error).foregroundStyle(Theme.danger) }
            }
        }
    }

    @ViewBuilder
    private func scanStatus(_ state: NewExpenseViewModel.ScanState) -> some View {
        switch state {
        case .none: EmptyView()
        case .scanning: HStack { ProgressView(); Text("Reading the receipt…") }
        case .filled: Label("Filled from the receipt. Check every field.", systemImage: "sparkles").foregroundStyle(Theme.steel)
        case .attachedOnly(let message): Label(message, systemImage: "paperclip").foregroundStyle(.secondary)
        case .failed(let message): Text(message).foregroundStyle(Theme.danger)
        }
    }
}

/// Shrinks photos before upload: receipts stay readable while uploads stay fast on site connections.
enum ReceiptImage {
    static func jpeg(from data: Data) -> Data? {
        guard let image = UIImage(data: data) else { return nil }
        return jpeg(from: image)
    }

    static func jpeg(from image: UIImage, maxDimension: CGFloat = 2000) -> Data? {
        let longest = max(image.size.width, image.size.height)
        let scale = longest > maxDimension ? maxDimension / longest : 1
        let size = CGSize(width: image.size.width * scale, height: image.size.height * scale)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let resized = UIGraphicsImageRenderer(size: size, format: format).image { _ in
            image.draw(in: CGRect(origin: .zero, size: size))
        }
        return resized.jpegData(compressionQuality: 0.8)
    }
}

struct CameraPicker: UIViewControllerRepresentable {
    static var isAvailable: Bool { UIImagePickerController.isSourceTypeAvailable(.camera) }

    let onImage: (UIImage) -> Void
    @Environment(\.dismiss) private var dismiss

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ controller: UIImagePickerController, context: Context) {}

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let parent: CameraPicker
        init(_ parent: CameraPicker) { self.parent = parent }

        func imagePickerController(_ picker: UIImagePickerController,
                                   didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
            if let image = info[.originalImage] as? UIImage { parent.onImage(image) }
            parent.dismiss()
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
            parent.dismiss()
        }
    }
}
