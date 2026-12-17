import java.lang.reflect.Method;

public class ApiDump {
    public static void main(String[] args) throws Exception {
        String[] classes = {
            "com.change_vision.jude.api.inf.editor.IUseCaseDiagramEditor",
            "com.change_vision.jude.api.inf.editor.UseCaseDiagramEditor",
            "com.change_vision.jude.api.inf.model.IUseCaseDiagramEditor",
            "com.change_vision.jude.api.inf.model.IUseCase",
            "com.change_vision.jude.api.inf.model.IActor"
        };
        for (String name : classes) {
            try {
                Class<?> c = Class.forName(name);
                System.out.println("=== " + name + " ===");
                for (Method m : c.getMethods()) {
                    if (m.getDeclaringClass().getName().startsWith("com.change_vision")) {
                        System.out.println("  " + m);
                    }
                }
            } catch (Throwable e) {
                System.out.println("=== " + name + " === NOT FOUND");
            }
        }
    }
}
