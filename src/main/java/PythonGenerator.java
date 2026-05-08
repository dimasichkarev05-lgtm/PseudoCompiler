public class PythonGenerator extends PseudocodeBaseVisitor<String> {

    // Переменная для контроля отступов (табуляции) в Python
    private int indentLevel = 0;

    private String getIndent() {
        return "    ".repeat(indentLevel);
    }

    // Стартуем с обработки главного блока
    @Override
    public String visitProgram(PseudocodeParser.ProgramContext ctx) {
        StringBuilder functionsCode = new StringBuilder();
        StringBuilder mainCode = new StringBuilder();

        // Сортируем: функции отправляем в одну копилку, обычный код - в другую
        for (PseudocodeParser.StatementContext stmt : ctx.block().statement()) {
            if (stmt.funcDecl() != null) {
                // Для функций отступ сбрасываем в 0
                int oldIndent = indentLevel;
                indentLevel = 0;
                functionsCode.append(visit(stmt)).append("\n\n");
                indentLevel = oldIndent;
            } else {
                mainCode.append(getIndent()).append(visit(stmt)).append("\n");
            }
        }
        // В Python функции должны быть объявлены до их использования (наверху файла)
        return functionsCode.toString() + mainCode.toString();
    }

    // Обход любого блока инструкций
    @Override
    public String visitBlock(PseudocodeParser.BlockContext ctx) {
        StringBuilder builder = new StringBuilder();
        for (PseudocodeParser.StatementContext stmt : ctx.statement()) {
            builder.append(getIndent()).append(visit(stmt)).append("\n");
        }
        return builder.toString();
    }

    // Генерируем if ... elif ... else
    @Override
    public String visitIfStmt(PseudocodeParser.IfStmtContext ctx) {
        StringBuilder builder = new StringBuilder();
        builder.append("if ").append(visit(ctx.expr())).append(":\n");

        indentLevel++;
        builder.append(visit(ctx.thenBlock));
        indentLevel--;

        // НОВОЕ: Обрабатываем цепочку "иначе если" (elif)
        for (PseudocodeParser.ElseIfBranchContext elseIfCtx : ctx.elseIfBranch()) {
            builder.append(getIndent()).append("elif ").append(visit(elseIfCtx.expr())).append(":\n");
            indentLevel++;
            builder.append(visit(elseIfCtx.block()));
            indentLevel--;
        }

        if (ctx.elseBlock != null) {
            builder.append(getIndent()).append("else:\n");
            indentLevel++;
            builder.append(visit(ctx.elseBlock));
            indentLevel--;
        }

        String result = builder.toString();
        if (result.endsWith("\n")) result = result.substring(0, result.length() - 1);
        return result;
    }

    // Генерируем цикл while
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

    // Генерируем цикл for
    @Override
    public String visitForStmt(PseudocodeParser.ForStmtContext ctx) {
        StringBuilder builder = new StringBuilder();
        // Достаем имя переменной (например, 'i') и стартовое значение
        String varName = ctx.assignment().ID().getText();
        String startValue = visit(ctx.assignment().expr());
        String endValue = visit(ctx.expr());

        // В Python range() не включает правую границу, поэтому добавляем + 1
        builder.append("for ").append(varName).append(" in range(").append(startValue).append(", ").append(endValue).append(" + 1):\n");

        indentLevel++;
        builder.append(visit(ctx.block()));
        indentLevel--;

        String result = builder.toString();
        if (result.endsWith("\n")) result = result.substring(0, result.length() - 1);
        return result;
    }

    @Override
    public String visitVarDecl(PseudocodeParser.VarDeclContext ctx) {
        return ctx.ID().getText() + " = " + visit(ctx.expr());
    }

    @Override
    public String visitAssignment(PseudocodeParser.AssignmentContext ctx) {
        return ctx.ID().getText() + " = " + visit(ctx.expr());
    }

    @Override
    public String visitIoStmt(PseudocodeParser.IoStmtContext ctx) {
        if (ctx.getText().startsWith("вывести")) {
            return "print(" + visit(ctx.expr()) + ")";
        } else if (ctx.getText().startsWith("ввести")) {
            return ctx.ID().getText() + " = int(input())";
        }
        return "";
    }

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

    // 2. ДОБАВЛЯЕМ ЭТИ НОВЫЕ МЕТОДЫ В КОНЕЦ КЛАССА:
    @Override
    public String visitFuncDecl(PseudocodeParser.FuncDeclContext ctx) {
        StringBuilder builder = new StringBuilder();
        String funcName = ctx.ID(0).getText(); // Нулевой ID - это имя функции

        builder.append("def ").append(funcName).append("(");
        // Собираем аргументы (ID начиная с первого)
        for (int i = 1; i < ctx.ID().size(); i++) {
            builder.append(ctx.ID(i).getText());
            if (i < ctx.ID().size() - 1) builder.append(", ");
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
        // Собираем переданные параметры
        for (int i = 0; i < ctx.expr().size(); i++) {
            builder.append(visit(ctx.expr(i)));
            if (i < ctx.expr().size() - 1) builder.append(", ");
        }
        builder.append(")");
        return builder.toString();
    }
}