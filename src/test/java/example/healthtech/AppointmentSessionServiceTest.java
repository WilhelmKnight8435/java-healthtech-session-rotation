package example.healthtech;

public final class AppointmentSessionServiceTest {
    public static void main(String[] args) {
        FakeGateway gateway = new FakeGateway();
        String[] sent = new String[1];
        AppointmentSessionService service = new AppointmentSessionService(gateway, (patient, message) -> sent[0] = message);
        AppointmentSessionService.RotationResult result = service.rotateForAppointment("apt-104", "patient-22", "old-7", "refresh-1");
        check("ROTATED_AND_REVOKED".equals(result.status()), "business decision");
        check("new-9".equals(result.newSessionId()), "new session selected");
        check("old-7".equals(gateway.revoked), "old session revoked");
        check(sent[0].contains("apt-104") && !sent[0].contains("diagnosis"), "safe notification");
        System.out.println("AppointmentSessionServiceTest passed");
    }

    private static void check(boolean condition, String label) { if (!condition) throw new AssertionError(label); }

    private static final class FakeGateway implements AppointmentSessionService.SessionGateway {
        String revoked;
        public String createSession(String userId, String idempotencyKey) { return "created-8"; }
        public String refreshSession(String refreshToken) { return "new-9"; }
        public void revokeSession(String sessionId) { revoked = sessionId; }
    }
}
