grammar Pseudocode;

// ==========================================
// ПАРСЕР (Синтаксические правила)
// Описывает логику и структуру программы
// ==========================================

program: block EOF; // Программа - это набор инструкций до конца файла

block: statement*;  // Блок - это набор инструкций

statement: varDecl        // Объявление переменной
         | assignment     // Присваивание
         | ifStmt         // Условие
         | whileStmt      // Цикл while
         | forStmt        // Цикл for
         | ioStmt         // Ввод/Вывод
         | funcDecl       // Объявление функции
         | returnStmt     // Возврат из функции
         | funcCallStmt   // Вызов функции как отдельная инструкция
         ;

varDecl: 'переменная' ID '=' expr;
assignment: ID '=' expr;

// Теперь мы четко разделяем thenBlock и elseBlock
ifStmt: 'если' '(' expr ')' 'то' thenBlock=block elseIfBranch* ('иначе' elseBlock=block)? 'конец';
elseIfBranch: 'иначе' 'если' '(' expr ')' 'то' block;


whileStmt: 'цикл' 'пока' '(' expr ')' block 'конец';
forStmt: 'цикл' 'от' assignment 'до' expr block 'конец';

ioStmt: 'ввести' '(' ID ')'
      | 'вывести' '(' expr ')'
      ;

funcDecl: 'функция' ID '(' (ID (',' ID)*)? ')' block 'конец';
returnStmt: 'вернуть' expr;

funcCallStmt: funcCall;
funcCall: ID '(' (expr (',' expr)*)? ')';

// ВЫРАЖЕНИЯ (Здесь важен порядок: умножение выше сложения)
expr: expr op=('*' | '/') expr                     # MulDivExpr
    | expr op=('+' | '-') expr                     # AddSubExpr
    | expr op=('<' | '<=' | '>' | '>=' | '==' | '!=') expr # CompExpr
    | funcCall                                     # FuncCallExpr
    | ID                                           # IdExpr
    | INT                                          # IntExpr
    | STRING                                       # StringExpr
    | '(' expr ')'                                 # ParenExpr
    ;

// ==========================================
// ЛЕКСЕР (Правила для токенов/слов)
// Описывает из каких символов состоят слова
// ==========================================

INT: [0-9]+; // Целые числа
STRING: '"' ~["]* '"'; // Строки в двойных кавычках
ID: [a-zA-Zа-яА-Я_][a-zA-Zа-яА-Я0-9_]*; // Имена переменных (поддержка кириллицы и латиницы)

// Пропускаем пробелы, табы, переносы строк
WS: [ \t\r\n]+ -> skip;

// Пропускаем комментарии (строки, начинающиеся с //)
COMMENT: '//' ~[\r\n]* -> skip;