import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.tree.ParseTree;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

public class Main {
    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(System.err, true, StandardCharsets.UTF_8));
        // Наш тестовый код на псевдокоде
        String pseudocode = """
                переменная x = 10
                y = 20
                вывести(x + y)
                """;

        // 1. Лексический анализ (разбиваем текст на токены)
        PseudocodeLexer lexer = new PseudocodeLexer(CharStreams.fromString(pseudocode));
        CommonTokenStream tokens = new CommonTokenStream(lexer);

        // 2. Синтаксический анализ (строим дерево)
        PseudocodeParser parser = new PseudocodeParser(tokens);
        ParseTree tree = parser.program();

        // 3. СЕМАНТИЧЕСКИЙ АНАЛИЗ
        try {
            SemanticAnalyzer semanticAnalyzer = new SemanticAnalyzer();
            semanticAnalyzer.visit(tree);
            System.out.println("Семантический анализ пройден успешно. Ошибок нет.\n");
        } catch (RuntimeException e) {
            System.err.println(e.getMessage());
            return; // Прерываем компиляцию, генераторы запускать не нужно!
        }

        // 4. Генерация кода (передаем дерево нашему визитору)
        PythonGenerator pythonGenerator = new PythonGenerator();
        String pythonCode = pythonGenerator.visit(tree);

        // 5. ВЫЗОВ JAVA ГЕНЕРАТОРА
        JavaGenerator javaGenerator = new JavaGenerator();
        String javaCode = javaGenerator.visit(tree);

        // Выводим результат!
        System.out.println("=== Исходный псевдокод ===");
        System.out.println(pseudocode);
        System.out.println("=== Сгенерированный код Python ===");
        System.out.println(pythonCode);
        System.out.println("\n=== Сгенерированный код Java ===");
        System.out.println(javaCode);
    }
}