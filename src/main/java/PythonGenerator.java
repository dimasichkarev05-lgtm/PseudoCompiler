// ==============================================================================
// Класс-генератор для языка Python.
// Задача этого класса — перевести дерево AST в синтаксис Python.
// Главная особенность Python — блоки кода выделяются отступами (пробелами),
// а не фигурными скобками, поэтому контроль переменной indentLevel здесь критически важен.
// ==============================================================================
public class PythonGenerator extends PseudocodeBaseVisitor<String> {

    // В Python нет необходимости оборачивать код в класс или метод main,
    // поэтому глобальный код начинается с нулевого отступа.
    private int indentLevel = 0;

    /**
     * Вспомогательный метод для генерации отступов.
     * Возвращает 4 пробела на каждый уровень вложенности.
     */
    private String getIndent() {
        return "    ".repeat(indentLevel);
    }

    /**
     * Обработка всей программы. В Python функции должны быть объявлены ДО того,
     * как они будут вызваны (hoisting сверху вниз).
     */
    @Override
    public String visitProgram(PseudocodeParser.ProgramContext ctx) {
        StringBuilder functionsCode = new StringBuilder();
        StringBuilder mainCode = new StringBuilder();

        // Сортируем: все объявления функций отправляем на самый верх файла,
        // а обычные инструкции (основной скрипт) - вниз.
        for (PseudocodeParser.StatementContext stmt : ctx.block().statement()) {
            if (stmt.funcDecl() != null) {
                // Для функций отступ сбрасываем в 0 (они объявляются на глобальном уровне)
                int oldIndent = indentLevel;
                indentLevel = 0;
                functionsCode.append(visit(stmt)).append("\n\n");
                indentLevel = oldIndent;
            } else {
                mainCode.append(getIndent()).append(visit(stmt)).append("\n");
            }
        }
        // Склеиваем результат: сначала функции, затем основной код
        return functionsCode.toString() + mainCode.toString();
    }

    /**
     * Обход любого блока инструкций. Склеивает инструкции с учетом их отступов.
     */
    @Override
    public String visitBlock(PseudocodeParser.BlockContext ctx) {
        StringBuilder builder = new StringBuilder();
        for (PseudocodeParser.StatementContext stmt : ctx.statement()) {
            builder.append(getIndent()).append(visit(stmt)).append("\n");
        }
        return builder.toString();
    }

    /**
     * Обработка условного оператора (включая ветки elif и else).
     * В конце условия ставится двоеточие.
     */
    @Override
    public String visitIfStmt(PseudocodeParser.IfStmtContext ctx) {
        StringBuilder builder = new StringBuilder();
        builder.append("if ").append(visit(ctx.expr())).append(":\n");

        indentLevel++;
        builder.append(visit(ctx.thenBlock));
        indentLevel--;

        // Обрабатываем цепочку "иначе если", переводя их в Python-синтаксис (elif)
        for (PseudocodeParser.ElseIfBranchContext elseIfCtx : ctx.elseIfBranch()) {
            builder.append(getIndent()).append("elif ").append(visit(elseIfCtx.expr())).append(":\n");
            indentLevel++;
            builder.append(visit(elseIfCtx.block()));
            indentLevel--;
        }

        // Обрабатываем ветку "иначе" (else)
        if (ctx.elseBlock != null) {
            builder.append(getIndent()).append("else:\n");
            indentLevel++;
            builder.append(visit(ctx.elseBlock));
            indentLevel--;
        }

        String result = builder.toString();
        // Убираем последний перенос строки для избежания пустых строк при склейке
        if (result.endsWith("\n")) result = result.substring(0, result.length() - 1);
        return result;
    }

    /**
     * Генерируем цикл while (пока).
     */
    @Override
    public String visitWhileStmt(PseudocodeParser.WhileStmtContext ctx) {
        StringBuilder builder = new StringBuilder();
        builder.append("while ").append(visit(ctx.expr())).append(":\n");

        indentLevel++;
        builder.append(visit(ctx.block()));
        indentLevel--;

        String result = builder.toString();
        if (result.endsWith("\n")) result = result.substring(0, result.length() - 1);
        return result;
    }

    /**
     * Генерируем цикл for со счетчиком.
     * В Python он реализуется через функцию range(старт, стоп, шаг).
     */
    @Override
    public String visitForStmt(PseudocodeParser.ForStmtContext ctx) {
        StringBuilder builder = new StringBuilder();
        String varName = ctx.assignment().ID().getText();
        String startValue = visit(ctx.assignment().expr());
        String endValue = visit(ctx.expr(0));

        // Достаем шаг. Если его нет, по умолчанию берем "1"
        String stepValue = ctx.step != null ? visit(ctx.step) : "1";

        // Функция range в Python не включает конечное значение, поэтому мы прибавляем + 1.
        builder.append("for ").append(varName).append(" in range(")
                .append(startValue).append(", ").append(endValue).append(" + 1, ").append(stepValue).append("):\n");

        indentLevel++;
        builder.append(visit(ctx.block()));
        indentLevel--;

        String result = builder.toString();
        if (result.endsWith("\n")) result = result.substring(0, result.length() - 1);
        return result;
    }

    /**
     * В Python нет ключевых слов для объявления переменной или явных типов.
     * Поэтому varDecl (объявление) и assignment (присваивание) выглядят одинаково.
     */
    @Override
    public String visitVarDecl(PseudocodeParser.VarDeclContext ctx) {
        return ctx.ID().getText() + " = " + visit(ctx.expr());
    }

    @Override
    public String visitAssignment(PseudocodeParser.AssignmentContext ctx) {
        return ctx.ID().getText() + " = " + visit(ctx.expr());
    }

    /**
     * Операции ввода/вывода.
     * Транслируются в встроенные функции print() и input().
     */
    @Override
    public String visitIoStmt(PseudocodeParser.IoStmtContext ctx) {
        if (ctx.getText().startsWith("вывести")) {
            return "print(" + visit(ctx.expr()) + ")";
        } else if (ctx.getText().startsWith("ввести")) {
            // Оборачиваем ввод в int(), так как по заданию ожидаем числа
            return ctx.ID().getText() + " = int(input())";
        }
        return "";
    }

    /**
     * Обработка сложения и вычитания.
     * Включает важную эвристику: Python падает с ошибкой, если попытаться сложить
     * строку и число (в отличие от Java). Поэтому, если мы замечаем в выражении
     * кавычки, мы принудительно оборачиваем обе части в функцию str().
     */
    @Override
    public String visitAddSubExpr(PseudocodeParser.AddSubExprContext ctx) {
        String left = visit(ctx.expr(0));
        String right = visit(ctx.expr(1));
        String op = ctx.op.getText();

        if (op.equals("+")) {
            // Эвристика типов: если одна из частей содержит кавычки - это склейка строк
            if (left.contains("\"") || right.contains("\"")) {
                return "str(" + left + ") + str(" + right + ")";
            }
            // Иначе это обычное математическое сложение
            return left + " + " + right;
        }

        // Для минуса всегда обычная математика
        return left + " " + op + " " + right;
    }

    @Override
    public String visitMulDivExpr(PseudocodeParser.MulDivExprContext ctx) {
        return visit(ctx.expr(0)) + " " + ctx.op.getText() + " " + visit(ctx.expr(1));
    }

    // Обработка операций сравнения (<, >, ==)
    @Override
    public String visitCompExpr(PseudocodeParser.CompExprContext ctx) {
        return visit(ctx.expr(0)) + " " + ctx.op.getText() + " " + visit(ctx.expr(1));
    }

    @Override
    public String visitIntExpr(PseudocodeParser.IntExprContext ctx) {
        return ctx.INT().getText();
    }

    @Override
    public String visitStringExpr(PseudocodeParser.StringExprContext ctx) {
        return ctx.STRING().getText();
    }

    @Override
    public String visitIdExpr(PseudocodeParser.IdExprContext ctx) {
        return ctx.ID().getText();
    }

    // ==============================================================================
    // БЛОК РАБОТЫ С ФУНКЦИЯМИ
    // ==============================================================================

    /**
     * Объявление функции (def).
     * Типы данных параметров в Python игнорируются, мы достаем только имена.
     */
    @Override
    public String visitFuncDecl(PseudocodeParser.FuncDeclContext ctx) {
        StringBuilder builder = new StringBuilder();
        String funcName = ctx.ID().getText();

        builder.append("def ").append(funcName).append("(");
        // Читаем параметры из ctx.param()
        for (int i = 0; i < ctx.param().size(); i++) {
            builder.append(ctx.param(i).ID().getText()); // Достаем только имя, без типа
            if (i < ctx.param().size() - 1) builder.append(", ");
        }
        builder.append("):\n");

        indentLevel++;
        builder.append(visit(ctx.block()));
        indentLevel--;

        String result = builder.toString();
        if (result.endsWith("\n")) result = result.substring(0, result.length() - 1);
        return result;
    }

    @Override
    public String visitReturnStmt(PseudocodeParser.ReturnStmtContext ctx) {
        return "return " + visit(ctx.expr());
    }

    @Override
    public String visitFuncCallStmt(PseudocodeParser.FuncCallStmtContext ctx) {
        return visit(ctx.funcCall()); // Если вызов функции - это отдельная строчка кода
    }

    @Override
    public String visitFuncCall(PseudocodeParser.FuncCallContext ctx) {
        StringBuilder builder = new StringBuilder();
        builder.append(ctx.ID().getText()).append("(");
        // Собираем переданные параметры при вызове функции
        for (int i = 0; i < ctx.expr().size(); i++) {
            builder.append(visit(ctx.expr(i)));
            if (i < ctx.expr().size() - 1) builder.append(", ");
        }
        builder.append(")");
        return builder.toString();
    }

    @Override
    public String visitFloatExpr(PseudocodeParser.FloatExprContext ctx) {
        return ctx.FLOAT().getText();
    }

    /**
     * Обработка логики. Заменяем русские 'и'/'или' на питоновские 'and' / 'or'.
     */
    @Override
    public String visitLogicalExpr(PseudocodeParser.LogicalExprContext ctx) {
        String left = visit(ctx.expr(0));
        String right = visit(ctx.expr(1));
        // Переводим русские союзы
        String op = ctx.op.getText().equals("и") ? "and" : "or";
        return left + " " + op + " " + right;
    }
}