public class JavaGenerator extends PseudocodeBaseVisitor<String> {

    // Начинаем с отступа в 2 табуляции (так как код будет внутри class и main)
    private int indentLevel = 2;

    private String getIndent() {
        return "    ".repeat(indentLevel);
    }

    // Точка входа: оборачиваем код в класс Main и метод main
    @Override
    public String visitProgram(PseudocodeParser.ProgramContext ctx) {
        StringBuilder functionsCode = new StringBuilder();
        StringBuilder mainCode = new StringBuilder();

        for (PseudocodeParser.StatementContext stmt : ctx.block().statement()) {
            if (stmt.funcDecl() != null) {
                // В Java функции живут внутри класса, поэтому базовый отступ 1 табуляция
                int oldIndent = indentLevel;
                indentLevel = 1;
                functionsCode.append(getIndent()).append(visit(stmt)).append("\n\n");
                indentLevel = oldIndent;
            } else {
                mainCode.append(getIndent()).append(visit(stmt)).append("\n");
            }
        }

        StringBuilder builder = new StringBuilder();
        builder.append("import java.util.Scanner;\n\n");
        builder.append("public class GeneratedProgram {\n");

        // Основной метод программы
        builder.append("    public static void main(String[] args) {\n");
        builder.append("        Scanner scanner = new Scanner(System.in);\n\n");
        builder.append(mainCode);
        builder.append("    }\n\n");

        // Вставляем все функции после метода main
        builder.append(functionsCode);

        builder.append("}\n");
        return builder.toString();
    }

    @Override
    public String visitIfStmt(PseudocodeParser.IfStmtContext ctx) {
        StringBuilder builder = new StringBuilder();
        builder.append("if (").append(visit(ctx.expr())).append(") {\n");

        indentLevel++;
        for (PseudocodeParser.StatementContext stmt : ctx.thenBlock.statement()) {
            builder.append(getIndent()).append(visit(stmt)).append("\n");
        }
        indentLevel--;
        builder.append(getIndent()).append("}");

        // НОВОЕ: Обрабатываем цепочку "иначе если" (else if)
        for (PseudocodeParser.ElseIfBranchContext elseIfCtx : ctx.elseIfBranch()) {
            builder.append(" else if (").append(visit(elseIfCtx.expr())).append(") {\n");
            indentLevel++;
            for (PseudocodeParser.StatementContext stmt : elseIfCtx.block().statement()) {
                builder.append(getIndent()).append(visit(stmt)).append("\n");
            }
            indentLevel--;
            builder.append(getIndent()).append("}");
        }

        if (ctx.elseBlock != null) {
            builder.append(" else {\n");
            indentLevel++;
            for (PseudocodeParser.StatementContext stmt : ctx.elseBlock.statement()) {
                builder.append(getIndent()).append(visit(stmt)).append("\n");
            }
            indentLevel--;
            builder.append(getIndent()).append("}");
        }
        return builder.toString();
    }

    @Override
    public String visitWhileStmt(PseudocodeParser.WhileStmtContext ctx) {
        StringBuilder builder = new StringBuilder();
        builder.append("while (").append(visit(ctx.expr())).append(") {\n");

        indentLevel++;
        for (PseudocodeParser.StatementContext stmt : ctx.block().statement()) {
            builder.append(getIndent()).append(visit(stmt)).append("\n");
        }
        indentLevel--;

        builder.append(getIndent()).append("}");
        return builder.toString();
    }

    @Override
    public String visitForStmt(PseudocodeParser.ForStmtContext ctx) {
        StringBuilder builder = new StringBuilder();
        String varName = ctx.assignment().ID().getText();
        String startValue = visit(ctx.assignment().expr());
        String endValue = visit(ctx.expr());

        // Генерируем классический for (var i = 1; i <= 5; i++)
        builder.append("for (var ").append(varName).append(" = ").append(startValue)
                .append("; ").append(varName).append(" <= ").append(endValue)
                .append("; ").append(varName).append("++) {\n");

        indentLevel++;
        for (PseudocodeParser.StatementContext stmt : ctx.block().statement()) {
            builder.append(getIndent()).append(visit(stmt)).append("\n");
        }
        indentLevel--;

        builder.append(getIndent()).append("}");
        return builder.toString();
    }

    // В Java обязательно ставим точку с запятой в конце!
    @Override
    public String visitVarDecl(PseudocodeParser.VarDeclContext ctx) {
        return "var " + ctx.ID().getText() + " = " + visit(ctx.expr()) + ";";
    }

    @Override
    public String visitAssignment(PseudocodeParser.AssignmentContext ctx) {
        return ctx.ID().getText() + " = " + visit(ctx.expr()) + ";";
    }

    @Override
    public String visitIoStmt(PseudocodeParser.IoStmtContext ctx) {
        if (ctx.getText().startsWith("вывести")) {
            return "System.out.println(" + visit(ctx.expr()) + ");";
        } else if (ctx.getText().startsWith("ввести")) {
            return ctx.ID().getText() + " = scanner.nextInt();";
        }
        return "";
    }

    // Для математики и сравнений логика та же, что и в Python
    @Override
    public String visitAddSubExpr(PseudocodeParser.AddSubExprContext ctx) {
        return visit(ctx.expr(0)) + " " + ctx.op.getText() + " " + visit(ctx.expr(1));
    }

    @Override
    public String visitMulDivExpr(PseudocodeParser.MulDivExprContext ctx) {
        return visit(ctx.expr(0)) + " " + ctx.op.getText() + " " + visit(ctx.expr(1));
    }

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

    // 2. ДОБАВЛЯЕМ ЭТИ МЕТОДЫ В КОНЕЦ КЛАССА:
    @Override
    public String visitFuncDecl(PseudocodeParser.FuncDeclContext ctx) {
        StringBuilder builder = new StringBuilder();
        String funcName = ctx.ID(0).getText();

        // Хардкодим int для простоты (как в примере задания)
        builder.append("public static int ").append(funcName).append("(");

        for (int i = 1; i < ctx.ID().size(); i++) {
            builder.append("int ").append(ctx.ID(i).getText());
            if (i < ctx.ID().size() - 1) builder.append(", ");
        }
        builder.append(") {\n");

        indentLevel++;
        for (PseudocodeParser.StatementContext stmt : ctx.block().statement()) {
            builder.append(getIndent()).append(visit(stmt)).append("\n");
        }
        indentLevel--;

        builder.append(getIndent()).append("}");
        return builder.toString();
    }

    @Override
    public String visitReturnStmt(PseudocodeParser.ReturnStmtContext ctx) {
        return "return " + visit(ctx.expr()) + ";";
    }

    @Override
    public String visitFuncCallStmt(PseudocodeParser.FuncCallStmtContext ctx) {
        return visit(ctx.funcCall()) + ";";
    }

    @Override
    public String visitFuncCall(PseudocodeParser.FuncCallContext ctx) {
        StringBuilder builder = new StringBuilder();
        builder.append(ctx.ID().getText()).append("(");
        for (int i = 0; i < ctx.expr().size(); i++) {
            builder.append(visit(ctx.expr(i)));
            if (i < ctx.expr().size() - 1) builder.append(", ");
        }
        builder.append(")");
        return builder.toString();
    }
}