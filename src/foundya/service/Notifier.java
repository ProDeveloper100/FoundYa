package foundya.service;

import foundya.model.User;

public interface Notifier {
    void notify(User recipient, String message);
    void notify(int recipientId, String message);
}
