import Contacts
import Foundation
import UIKit

/**
 * Relays watch-initiated replies to iMessage/SMS or WhatsApp.
 *
 * iOS gives apps no silent "send message" API, so the send itself is done by
 * a user-installed Shortcut (see SETUP.md): we open
 * `shortcuts://run-shortcut` with the recipient and text, and the shortcut
 * calls the app's native "Send Message" action.
 *
 * Payload contract with the shortcuts:
 *   BridgeSMS       → input text "number|message"
 *   BridgeWhatsApp  → input text "name|message"   (WhatsApp resolves the name)
 */
enum Replier {

    private static let shortcutNames: [String: String] = [
        "sms": "BridgeSMS",
        "whatsapp": "BridgeWhatsApp",
    ]

    static func requestAuthorization() {
        let store = CNContactStore()
        guard CNContactStore.authorizationStatus(for: .contacts) == .notDetermined
        else { return }
        store.requestAccess(for: .contacts) { _, _ in }
    }

    /// Called from BleServer when the watch writes a 0x06 reply command.
    static func send(service: String, recipient: String, text: String) {
        guard let shortcut = shortcutNames[service] else {
            NSLog("[Bridge] reply: unknown service %@", service)
            return
        }
        // SMS needs a deliverable address; WhatsApp matches by contact name.
        let target = service == "sms"
            ? (resolveNumber(for: recipient) ?? recipient)
            : recipient
        var comps = URLComponents(string: "shortcuts://run-shortcut")!
        comps.queryItems = [
            URLQueryItem(name: "name", value: shortcut),
            URLQueryItem(name: "input", value: "text"),
            URLQueryItem(name: "text", value: "\(target)|\(text)"),
        ]
        guard let url = comps.url else { return }
        NSLog("[Bridge] reply via %@ -> %@", shortcut, target)
        DispatchQueue.main.async {
            UIApplication.shared.open(url) { ok in
                if !ok { NSLog("[Bridge] shortcuts open failed") }
            }
        }
    }

    /// Best-effort contact-name → phone-number lookup; nil if not found
    /// or permission not granted (caller falls back to the raw name).
    static func resolveNumber(for name: String) -> String? {
        guard CNContactStore.authorizationStatus(for: .contacts) == .authorized
        else { return nil }
        let store = CNContactStore()
        let keys: [CNKeyDescriptor] = [
            CNContactPhoneNumbersKey as CNKeyDescriptor,
            CNContactFormatter.descriptorForRequiredKeys(for: .fullName),
        ]
        guard let contact = try? store.unifiedContacts(
            matching: CNContact.predicateForContacts(matchingName: name),
            keysToFetch: keys
        ).first,
              let number = contact.phoneNumbers.first?.value.stringValue
        else { return nil }
        return number
    }
}
