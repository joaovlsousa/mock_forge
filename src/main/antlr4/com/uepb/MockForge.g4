grammar MockForge;

program     : statement* EOF ;

statement   : schemaDecl
            | varDecl
            | assignment
            | ifStmt
            | forStmt
            | emitStmt
            ;

// Definição de Schema: schema users = make_schema("users", string nome, int idade);
schemaDecl  : 'schema' ID '=' 'make_schema' '(' STRING (',' fieldDef)+ ')' ';' ;
fieldDef    : TYPE ID ;

// Variáveis e Atribuições
varDecl     : TYPE ID '=' expr ';' ;
assignment  : ID '=' expr ';' ;

// Estruturas de Controle
ifStmt      : 'if' '(' expr ')' block ('else' block)? ;
forStmt     : 'for' '(' forInit expr ';' forStep ')' block ;

forInit     : TYPE ID '=' expr ';'   # ForInitDecl
            | ID '=' expr ';'        # ForInitAssign
            ;

forStep     : ID '=' expr ;

// Comando Nativo de Saída baseado no Schema
emitStmt    : 'emit' '(' ID (',' expr)+ ')' ';' ;

block       : '{' statement+ '}' ;

// Expressões
expr        : '!' expr                                                # NotExpr
            | '-' expr                                                # UnaryMinusExpr
            | LEFT=expr op=('*'|'/'|'%') RIGHT=expr                   # MulDivExpr
            | LEFT=expr op=('+'|'-') RIGHT=expr                       # AddSubExpr
            | LEFT=expr op=('=='|'!='|'<'|'>'|'<='|'>=') RIGHT=expr   # RelExpr
            | LEFT=expr op=('&&'|'||') RIGHT=expr                     # LogicExpr
            | nativeFunc                                              # NativeCallExpr
            | '(' expr ')'                                            # ParenExpr
            | INT                                                     # IntLiteral
            | FLOAT                                                   # FloatLiteral
            | STRING                                                  # StringLiteral
            | BOOL                                                    # BoolLiteral
            | ID                                                      # VarRef
            ;

// Funções Nativas do Domínio
nativeFunc  : 'fake_name' '(' ')'                             # FakeName
            | 'fake_email' '(' ')'                            # FakeEmail
            | 'fake_bool' '(' ')'                             # FakeBool
            | 'fake_int' '(' expr ',' expr ')'                # FakeInt
            | 'fake_float' '(' expr ',' expr ')'              #                                                 FakeFloat
            ;

// Palavras reservadas e tipos
TYPE        : 'int' | 'float' | 'string' | 'bool' ;
BOOL        : 'true' | 'false' ;

SCHEMA      : 'schema' ;
MAKE_SCHEMA : 'make_schema' ;
EMIT        : 'emit' ;
IF          : 'if' ;
ELSE        : 'else' ;
FOR         : 'for' ;

FAKE_NAME   : 'fake_name' ;
FAKE_EMAIL  : 'fake_email' ;
FAKE_BOOL   : 'fake_bool' ;
FAKE_INT    : 'fake_int' ;
FAKE_FLOAT  : 'fake_float' ;

// Identificadores e Literais
ID          : [a-zA-Z_][a-zA-Z0-9_]* ;
FLOAT       : [0-9]+ '.' [0-9]+ ;
INT         : [0-9]+ ;
STRING      : '"' (~["\\\r\n] | '\\' .)* '"' ;

// Espaços em branco e comentários
WS          : [ \t\r\n]+ -> skip ;
COMMENT     : '//' ~[\r\n]* -> skip ;
BLOCK_COMMENT : '/*' .*? '*/' -> skip ;