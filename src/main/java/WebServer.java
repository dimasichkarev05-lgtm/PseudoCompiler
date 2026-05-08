import io.javalin.Javalin;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.tree.ParseTree;

public class WebServer {
    public static void main(String[] args) {
        // Создаем и запускаем сервер на порту 8080
        Javalin app = Javalin.create(config -> {
            // Указываем, что наши HTML файлы будут лежать в папке public
            config.staticFiles.add("/public");
        }).start(8080);

        System.out.println("🌐 Web-интерфейс запущен! Открой в браузере: http://localhost:8080");

        // Создаем API для компиляции
        app.post("/compile", ctx -> {
            String pseudocode = ctx.body(); // Получаем текст из левого окна
            String targetLang = ctx.queryParam("lang"); // Смотрим, какой язык выбран

            try {
                // Запускаем наше "ядро" компилятора
                PseudocodeLexer lexer = new PseudocodeLexer(CharStreams.fromString(pseudocode));
                PseudocodeParser parser = new PseudocodeParser(new CommonTokenStream(lexer));

                // Убираем системные ошибки в консоль, чтобы они не мешали
                lexer.removeErrorListeners();
                parser.removeErrorListeners();

                ParseTree tree = parser.program();

                // Проверяем семантику (Ошибки переменных)
                SemanticAnalyzer analyzer = new SemanticAnalyzer();
                analyzer.visit(tree);

                // Выбираем генератор
                String resultCode = "";
                if ("python".equals(targetLang)) {
                    resultCode = new PythonGenerator().visit(tree).trim();
                } else if ("java".equals(targetLang)) {
                    resultCode = new JavaGenerator().visit(tree).trim();
                }

                // Возвращаем успешный результат
                ctx.result(resultCode);
                ctx.status(200);

            } catch (RuntimeException e) {
                // Если семантический анализатор поймал ошибку - возвращаем её красным текстом
                ctx.result(e.getMessage());
                ctx.status(400); // 400 Bad Request
            }
        });
    }
}