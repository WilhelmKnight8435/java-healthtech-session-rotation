package example.healthtech;

public final class AppointmentSessionService {
    public interface SessionGateway {
        String createSession(String userId, String idempotencyKey);
        String refreshSession(String refreshToken);
        void revokeSession(String sessionId);
    }

    public interface NotificationSink { void send(String patientId, String message); }

    public record RotationResult(String status, String newSessionId, String message) {}

    private final SessionGateway sessions;
    private final NotificationSink notifications;

    public AppointmentSessionService(SessionGateway sessions, NotificationSink notifications) {
        this.sessions = sessions; this.notifications = notifications;
    }

    public RotationResult rotateForAppointment(String appointmentId, String patientId, String oldSessionId, String refreshToken) {
        String created = sessions.createSession(patientId, "appointment-" + appointmentId);
        String refreshed = sessions.refreshSession(refreshToken);
        String newSession = refreshed.isBlank() ? created : refreshed;
        sessions.revokeSession(oldSessionId);
        String message = "Appointment " + appointmentId + " is ready for your learning clinic";
        notifications.send(patientId, message);
        return new RotationResult("ROTATED_AND_REVOKED", newSession, message);
    }
}
