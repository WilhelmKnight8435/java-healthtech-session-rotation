package example.healthtech;

public final class AppointmentSessionExample {
    // The matching API capability is infrai.auth.session.refresh.
    public static void main(String[] args) {
        if (args.length != 3) throw new IllegalArgumentException("appointmentId patientId refreshToken");
        InfraiSessionClient client = new InfraiSessionClient("https://api.infrai.cc");
        AppointmentSessionService service = new AppointmentSessionService(client, (patient, message) -> System.out.println(message));
        AppointmentSessionService.RotationResult result = service.rotateForAppointment(args[0], args[1], "incumbent-session", args[2]);
        System.out.println(result.status() + " session=" + result.newSessionId());
    }
}
