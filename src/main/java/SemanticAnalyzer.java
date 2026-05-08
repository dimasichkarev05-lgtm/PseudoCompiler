import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

public class SemanticAnalyzer extends PseudocodeBaseVisitor<Void> {

    // Стек для хранения "областей видимости". 
    // Когда мы заходим в функцию, мы создаем новую область для её локальных параметров.
    private final Deque<Set<String>> scopes = new ArrayDeque<>();
    // Отдельный список для хранения названий функций
    private final Set<String> declaredFunctions = new HashSet<>();

    public SemanticAnalyzer() {
        // При запуске создаем глобальную область видимости
        scopes.push(new HashSet<>());
    }

    @Override
    public Void visitProgram(PseudocodeParser.ProgramContext ctx) {
        // ПЕРВЫЙ ПРОХОД: Ищем и запоминаем все функции в программе до начала проверки
        for (PseudocodeParser.StatementContext stmt : ctx.block().statement()) {
            if (stmt.funcDecl() != null) {
                String funcName = stmt.funcDecl().ID(0).getText();
                declaredFunctions.add(funcName);
            }
        }
        // ВТОРОЙ ПРОХОД: Запускаем стандартную проверку всего блока
        return visit(ctx.block());
    }

    // Вспомогательный метод: добавить переменную
    private void declareVariable(String name) {
        scopes.peek().add(name); // Добавляем в текущую (верхнюю) область
    }

    // Вспомогательный метод: проверить, существует ли переменная
    private boolean isVariableDeclared(String name) {
        for (Set<String> scope : scopes) {
            if (scope.contains(name)) return true;
        }
        return false;
    }

    @Override
    public Void visitVarDecl(PseudocodeParser.VarDeclContext ctx) {
        String varName = ctx.ID().getText();
        declareVariable(varName); // Запоминаем, что переменная объявлена
        return visitChildren(ctx);
    }

    @Override
    public Void visitAssignment(PseudocodeParser.AssignmentContext ctx) {
        String varName = ctx.ID().getText();
        if (!isVariableDeclared(varName)) {
            // Если пытаемся присвоить значение неизвестной переменной - падаем с ошибкой!
            throw new RuntimeException("ОШИБКА КОМПИЛЯЦИИ: Переменная '" + varName + "' не объявлена перед присваиванием!");
        }
        return visitChildren(ctx);
    }

    @Override
    public Void visitForStmt(PseudocodeParser.ForStmtContext ctx) {
        // 1. Открываем новую локальную область видимости специально для цикла
        scopes.push(new HashSet<>());

        // 2. Неявно "объявляем" переменную-счетчик (например, 'i')
        // Берем её имя прямо из левой части выражения (i = 1)
        String varName = ctx.assignment().ID().getText();
        declareVariable(varName);

        // 3. Теперь проверяем всё остальное: само присваивание, условие и тело цикла
        visitChildren(ctx);

        // 4. Закрываем область видимости (переменная 'i' "умирает" после завершения цикла)
        scopes.pop();

        return null;
    }

    @Override
    public Void visitIdExpr(PseudocodeParser.IdExprContext ctx) {
        String varName = ctx.ID().getText();
        if (!isVariableDeclared(varName)) {
            // Если используем неизвестную переменную (например, в условии или математике)
            throw new RuntimeException("ОШИБКА КОМПИЛЯЦИИ: Использование необъявленной переменной '" + varName + "'!");
        }
        return null;
    }

    @Override
    public Void visitFuncDecl(PseudocodeParser.FuncDeclContext ctx) {
        String funcName = ctx.ID(0).getText();
        //declaredFunctions.add(funcName); // Запоминаем имя функции

        scopes.push(new HashSet<>()); // Открываем новую область видимости для функции

        // Запоминаем параметры функции как локальные переменные
        for (int i = 1; i < ctx.ID().size(); i++) {
            declareVariable(ctx.ID(i).getText());
        }

        visit(ctx.block()); // Проверяем всё, что внутри функции

        scopes.pop(); // Закрываем область видимости при выходе из функции
        return null;
    }

    @Override
    public Void visitFuncCall(PseudocodeParser.FuncCallContext ctx) {
        String funcName = ctx.ID().getText();
        if (!declaredFunctions.contains(funcName)) {
            throw new RuntimeException("ОШИБКА КОМПИЛЯЦИИ: Вызов несуществующей функции '" + funcName + "'!");
        }
        return visitChildren(ctx);
    }
}