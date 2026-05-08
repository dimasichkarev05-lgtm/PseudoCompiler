import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.tree.ParseTree;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

public class SimpleTester {

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(System.err, true, StandardCharsets.UTF_8));
        System.out.println("🚀 Запуск набора тестов компилятора...\n");

        // ==========================================
        // 1. ЛЕКСИЧЕСКИЕ ТЕСТЫ (Проверка токенизации)
        // Проверяем, что парсер правильно понимает кириллицу, спецсимволы и строки
        // ==========================================
        System.out.println("--- 1. ЛЕКСИЧЕСКИЕ ТЕСТЫ ---");
        runTest(
                "Распознавание кириллицы и чисел",
                "переменная Моя_Переменная123 = 100",
                "Моя_Переменная123 = 100",
                false
        );
        runTest(
                "Распознавание строк с пробелами",
                "переменная текст = \"Привет, мир!\"",
                "текст = \"Привет, мир!\"",
                false
        );

        // ==========================================
        // 2. СИНТАКСИЧЕСКИЕ ТЕСТЫ (Проверка грамматики)
        // Проверяем правильность построения дерева: приоритет операций и вложенность
        // ==========================================
        System.out.println("\n--- 2. СИНТАКСИЧЕСКИЕ ТЕСТЫ ---");
        runTest(
                "Приоритет математических операций",
                "переменная рез = 2 + 2 * 2", // Должно распарситься правильно без скобок
                "рез = 2 + 2 * 2",
                false
        );
        runTest(
                "Вложенные блоки условий",
                "если (1 < 2) то\n  если (2 < 3) то\n    вывести(1)\n  конец\nконец",
                "if 1 < 2:\n    if 2 < 3:\n        print(1)",
                false
        );

        // ==========================================
        // 3. СЕМАНТИЧЕСКИЕ ТЕСТЫ (Проверка типов и переменных)
        // Проверяем работу памяти, областей видимости и отлов логических ошибок
        // ==========================================
        System.out.println("\n--- 3. СЕМАНТИЧЕСКИЕ ТЕСТЫ ---");
        runTest(
                "Использование необъявленной переменной (Ожидаем ошибку)",
                "вывести(НеизвестнаяПеременная)",
                null,
                true // true = тест пройден, если компилятор бросил ошибку
        );
        runTest(
                "Вызов несуществующей функции (Ожидаем ошибку)",
                "вывести(магия())",
                null,
                true
        );

        // ==========================================
        // 4. ИНТЕГРАЦИОННЫЕ ТЕСТЫ (Полная компиляция)
        // Проверка совместной работы лексера, парсера, семантики и генератора
        // ==========================================
        System.out.println("\n--- 4. ИНТЕГРАЦИОННЫЕ ТЕСТЫ ---");
        String fullApp = """
                переменная x = 10
                цикл от i = 1 до 3
                    вывести("Итерация: " + i)
                конец
                функция тест(a)
                    вернуть a + 5
                конец
                вывести(тест(x))
                """;
        String expectedFullApp = """
                def тест(a):
                    return a + 5
                
                x = 10
                for i in range(1, 3 + 1):
                    print(str("Итерация: ") + str(i))
                print(тест(x))""";

        runTest("Компиляция полноценной программы с функциями и циклами", fullApp, expectedFullApp, false);

        // ==========================================
        // 5. ДЕМОНСТРАЦИЯ ПРОВАЛОВ (Специально сломанные тесты)
        // Показываем, как система реагирует, если компилятор ошибается или тест написан неверно
        // ==========================================
        System.out.println("\n--- 5. ДЕМОНСТРАЦИЯ ПРОВАЛОВ (Специально сломанные тесты) ---");

        runTest(
                "Несовпадение результата (Специально провален)",
                "переменная число = 5",
                "число = 999", // Специально ожидаем неправильный код, чтобы тест упал
                false
        );

        runTest(
                "Ожидалась ошибка, но код верный (Специально провален)",
                "переменная текст = \"Всё хорошо\"",
                null,
                true // Мы говорим тестеру ждать ошибку, но код абсолютно правильный!
        );

        System.out.println("\n✅ Все этапы тестирования успешно завершены!");
    }

    private static void runTest(String testName, String pseudocode, String expectedPython, boolean expectError) {
        System.out.print("[TEST] " + testName + " ... ");
        try {
            PseudocodeLexer lexer = new PseudocodeLexer(CharStreams.fromString(pseudocode));
            PseudocodeParser parser = new PseudocodeParser(new CommonTokenStream(lexer));

            // Чтобы не засорять консоль системными ошибками ANTLR во время тестов на ошибки
            lexer.removeErrorListeners();
            parser.removeErrorListeners();

            ParseTree tree = parser.program();

            SemanticAnalyzer analyzer = new SemanticAnalyzer();
            analyzer.visit(tree);

            if (expectError) {
                System.out.println("❌ ПРОВАЛЕН (Ожидалась ошибка, но компилятор сработал)");
                return;
            }

            PythonGenerator generator = new PythonGenerator();
            String actualPython = generator.visit(tree).trim();

            if (actualPython.equals(expectedPython.trim())) {
                System.out.println("✅ УСПЕШНО");
            } else {
                System.out.println("❌ ПРОВАЛЕН");
                System.out.println("Ожидалось:\n" + expectedPython);
                System.out.println("Получено:\n" + actualPython);
            }

        } catch (RuntimeException e) {
            if (expectError) {
                System.out.println("✅ УСПЕШНО (Поймана ошибка: " + e.getMessage() + ")");
            } else {
                System.out.println("❌ ПРОВАЛЕН (Неожиданная ошибка: " + e.getMessage() + ")");
            }
        }
    }
}