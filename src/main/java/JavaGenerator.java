// ==============================================================================
// Класс-генератор для языка Java.
// Наследуется от базового визитора (PseudocodeBaseVisitor), сгенерированного ANTLR.
// Задача этого класса — пройтись по дереву AST и превратить каждый его узел
// в валидный синтаксический код на языке Java.
// Тип <String> означает, что метод visit() для каждого узла будет возвращать строку (кусок кода).
// ==============================================================================
public class JavaGenerator extends PseudocodeBaseVisitor<String> {

    // В Java весь код должен находиться внутри класса и метода main.
    // Поэтому базовый отступ для основного кода равен 2 табуляциям (8 пробелов).
    private int indentLevel = 2;

    /**
     * Вспомогательный метод для генерации отступов.
     * Возвращает строку, состоящую из 4 пробелов, умноженных на текущий уровень вложенности.
     */
    private String getIndent() {
        return "    ".repeat(indentLevel);
    }

    /**
     * ГЛАВНАЯ ТОЧКА ВХОДА (Обработка всей программы).
     * Оборачивает транслированный код в стандартную структуру Java-приложения
     * (public class ... { public static void main(...) { ... } }).
     */
    @Override
    public String visitProgram(PseudocodeParser.ProgramContext ctx) {
        StringBuilder functionsCode = new StringBuilder();
        StringBuilder mainCode = new StringBuilder();

        // Проходим по всем инструкциям в главном блоке программы
        for (PseudocodeParser.StatementContext stmt : ctx.block().statement()) {
            // Разделяем логику: функции отправляем в одну строку, основной код - в другую.
            // Это нужно, так как в Java методы не могут объявляться внутри метода main.
            if (stmt.funcDecl() != null) {
                // В Java функции живут на уровне класса, поэтому сбрасываем отступ до 1 табуляции
                int oldIndent = indentLevel;
                indentLevel = 1;
                functionsCode.append(getIndent()).append(visit(stmt)).append("\n\n");
                indentLevel = oldIndent; // Возвращаем отступ обратно для main
            } else {
                mainCode.append(getIndent()).append(visit(stmt)).append("\n");
            }
        }

        // Собираем итоговый файл Java
        StringBuilder builder = new StringBuilder();
        builder.append("import java.util.Scanner;\n\n");
        builder.append("public class Main {\n");

        // Генерируем основной метод программы
        builder.append("    public static void main(String[] args) {\n");
        // Создаем Scanner заранее, чтобы команды ввода могли им пользоваться
        builder.append("        Scanner scanner = new Scanner(System.in);\n\n");
        builder.append(mainCode); // Вставляем тело программы
        builder.append("    }\n\n");

        // Вставляем все собранные функции после закрытия метода main
        builder.append(functionsCode);

        builder.append("}\n");
        return builder.toString();
    }

    /**
     * Обработка условного оператора (если ... иначе если ... иначе).
     */
    @Override
    public String visitIfStmt(PseudocodeParser.IfStmtContext ctx) {
        StringBuilder builder = new StringBuilder();
        // Генерируем блок "if"
        builder.append("if (").append(visit(ctx.expr())).append(") {\n");

        // Увеличиваем отступ для содержимого блока
        indentLevel++;
        for (PseudocodeParser.StatementContext stmt : ctx.thenBlock.statement()) {
            builder.append(getIndent()).append(visit(stmt)).append("\n");
        }
        indentLevel--; // Возвращаем отступ обратно
        builder.append(getIndent()).append("}");

        // Обрабатываем цепочку "иначе если" (else if), если они есть
        for (PseudocodeParser.ElseIfBranchContext elseIfCtx : ctx.elseIfBranch()) {
            builder.append(" else if (").append(visit(elseIfCtx.expr())).append(") {\n");
            indentLevel++;
            for (PseudocodeParser.StatementContext stmt : elseIfCtx.block().statement()) {
                builder.append(getIndent()).append(visit(stmt)).append("\n");
            }
            indentLevel--;
            builder.append(getIndent()).append("}");
        }

        // Обрабатываем ветку "иначе" (else), если она присутствует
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

    /**
     * Обработка цикла "пока" (while).
     */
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

    /**
     * Обработка цикла со счетчиком "от...до" (for).
     */
    @Override
    public String visitForStmt(PseudocodeParser.ForStmtContext ctx) {
        StringBuilder builder = new StringBuilder();
        String varName = ctx.assignment().ID().getText();       // Имя счетчика (например, i)
        String startValue = visit(ctx.assignment().expr());     // Начальное значение
        String endValue = visit(ctx.expr(0));                // Конечное значение
        // Определяем шаг. Если пользователь не указал его явно, используем 1.
        String stepValue = ctx.step != null ? visit(ctx.step) : "1";

        // Собираем классический Java for цикл: for (var i = 1; i <= 10; i += 1)
        builder.append("for (var ").append(varName).append(" = ").append(startValue)
                .append("; ").append(varName).append(" <= ").append(endValue)
                .append("; ").append(varName).append(" += ").append(stepValue).append(") {\n");

        indentLevel++;
        for (PseudocodeParser.StatementContext stmt : ctx.block().statement()) {
            builder.append(getIndent()).append(visit(stmt)).append("\n");
        }
        indentLevel--;

        builder.append(getIndent()).append("}");
        return builder.toString();
    }

    /**
     * Обработка объявления переменной.
     * Транслирует типы данных псевдокода в строгие типы Java (int, double, String, boolean).
     */
    @Override
    public String visitVarDecl(PseudocodeParser.VarDeclContext ctx) {
        String type = "var"; // Тип по умолчанию (Java 10+ умеет выводить типы через var)
        if (ctx.type() != null) {
            String pseudoType = ctx.type().getText();
            if (pseudoType.equals("целое")) type = "int";
            else if (pseudoType.equals("вещественное")) type = "double";
            else if (pseudoType.equals("строка")) type = "String";
            else if (pseudoType.equals("логическое")) type = "boolean";
        }
        // В Java инструкция обязательно завершается точкой с запятой
        return type + " " + ctx.ID().getText() + " = " + visit(ctx.expr()) + ";";
    }

    /**
     * Обработка операции присваивания (изменение существующей переменной).
     */
    @Override
    public String visitAssignment(PseudocodeParser.AssignmentContext ctx) {
        return ctx.ID().getText() + " = " + visit(ctx.expr()) + ";";
    }

    /**
     * Ввод/вывод.
     * Транслируется в System.out.println() или использование объекта Scanner.
     */
    @Override
    public String visitIoStmt(PseudocodeParser.IoStmtContext ctx) {
        if (ctx.getText().startsWith("вывести")) {
            return "System.out.println(" + visit(ctx.expr()) + ");";
        } else if (ctx.getText().startsWith("ввести")) {
            return ctx.ID().getText() + " = scanner.nextInt();";
        }
        return "";
    }

    // ==============================================================================
    // БЛОК МАТЕМАТИЧЕСКИХ И ЛОГИЧЕСКИХ ВЫРАЖЕНИЙ
    // ==============================================================================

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

    // ==============================================================================
    // БЛОК РАБОТЫ С ФУНКЦИЯМИ
    // ==============================================================================

    /**
     * Объявление функции (метода в терминах Java).
     */
    @Override
    public String visitFuncDecl(PseudocodeParser.FuncDeclContext ctx) {
        StringBuilder builder = new StringBuilder();
        String funcName = ctx.ID().getText();

        // Определяем тип возвращаемого значения. Если не указан - int (для обратной совместимости)
        String returnType = "int";
        if (ctx.type() != null) {
            String pseudoType = ctx.type().getText();
            if (pseudoType.equals("целое")) returnType = "int";
            else if (pseudoType.equals("вещественное")) returnType = "double";
            else if (pseudoType.equals("строка")) returnType = "String";
        }

        // Генерируем сигнатуру метода (public static <тип> <имя>)
        builder.append("public static ").append(returnType).append(" ").append(funcName).append("(");

        // Обрабатываем параметры функции с учетом их типов данных
        for (int i = 0; i < ctx.param().size(); i++) {
            String paramType = "int"; // По умолчанию считаем параметр целым числом
            if (ctx.param(i).type() != null) {
                String pType = ctx.param(i).type().getText();
                if (pType.equals("целое")) paramType = "int";
                else if (pType.equals("вещественное")) paramType = "double";
                else if (pType.equals("строка")) paramType = "String";
            }
            builder.append(paramType).append(" ").append(ctx.param(i).ID().getText());

            // Если параметр не последний, ставим запятую
            if (i < ctx.param().size() - 1) builder.append(", ");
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

    /**
     * Вызов функции, стоящий на отдельной строке (statement).
     */
    @Override
    public String visitFuncCallStmt(PseudocodeParser.FuncCallStmtContext ctx) {
        return visit(ctx.funcCall()) + ";";
    }

    /**
     * Сама логика вызова функции с передачей аргументов.
     */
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

    @Override
    public String visitFloatExpr(PseudocodeParser.FloatExprContext ctx) {
        return ctx.FLOAT().getText();
    }

    /**
     * Обработка логических операций. Заменяем русские 'и'/'или' на синтаксис Java ('&&', '||').
     */
    @Override
    public String visitLogicalExpr(PseudocodeParser.LogicalExprContext ctx) {
        String left = visit(ctx.expr(0));
        String right = visit(ctx.expr(1));
        String op = ctx.op.getText().equals("и") ? "&&" : "||";
        return left + " " + op + " " + right;
    }
}