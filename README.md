# MockForge — Compilador/Interpretador de DSL para Geração de Dados Sintéticos

**MockForge** é uma Linguagem de Domínio Específico (DSL) projetada para modelar esquemas de dados e gerar massas de registros fictícios com regras de negócio condicionais e repetitivas, exportando o resultado diretamente para scripts **SQL** (`.sql`) ou arquivos **JSON** (`.json`).

O processador da linguagem foi desenvolvido em **Java** utilizando **ANTLR v4** para a análise léxica e sintática, com uma arquitetura dividida em *Frontend* (validação semântica, sistema de tipos e controle de escopo via Tabela de Símbolos) e *Backend* (interpretador *tree-walking* e exportadores dinâmicos).

## 1. Arquitetura do Compilador

O fluxo de execução segue as etapas clássicas de processamento de linguagens:

1. **Análise Léxica (`MockForgeLexer`):** Tokeniza o código-fonte `.mf`, ignora espaços e comentários (`//` e `/* */`) e reporta caracteres inválidos indicando linha e coluna.
2. **Análise Sintática (`MockForgeParser`):** Valida a estrutura gramatical das declarações, expressões e blocos de controle, gerando a Árvore Sintática (Parse Tree).
3. **Análise Semântica (`compiler.front.SemanticVisitor`):** Percorre a árvore antes da execução utilizando a `SymbolTable` para garantir:
   * Declaração global e unicidade de colunas em `schema`.
   * Controle de escopo léxico em blocos (`if`/`else` e `for`).
   * Verificação de variáveis não declaradas ou redeclaradas.
   * Checagem estática de tipos em expressões aritméticas, relacionais e atribuições.
   * Validação de contrato (aridade e tipo posicional) entre `make_schema` e `emit`.
4. **Backend / Geração de Saída (`compiler.back.InterpreterVisitor`):** Executa a árvore validada em memória e delega a formatação final para `SqlExporter` ou `JsonExporter` conforme a extensão do arquivo de saída especificado.

### Estrutura de Pacotes

```text
src/main/
├── antlr4/
│   └── MockForge.g4                    # Definição da gramática léxica e sintática
└── java/com/uepb/
    ├── compiler/
    │   ├── front/
    │   │   ├── DataType.java           # Enumeração dos tipos primitivos e SCHEMA
    │   │   ├── SchemaDefinition.java   # Metadados de tabela e colunas
    │   │   ├── SymbolTable.java        # Pilha de escopos e registro de schemas
    │   │   └── SemanticVisitor.java    # Validador semântico
    │   └── back/
    │       ├── InterpreterVisitor.java # Interpretador e gerador de dados fictícios
    │       ├── OutputExporter.java     # Interface Strategy para exportação
    │       ├── SqlExporter.java        # Gerador de DDL (CREATE TABLE) e DML (INSERT)
    │       └── JsonExporter.java       # Gerador de objetos JSON estruturados
    ├── exceptions/
    │   └── SemanticException.java      # Exceção semântica com linha e coluna
    └── Main.java                       # Ponto de entrada da CLI
```

## 2. Especificação da Linguagem (Gramática)

### Tipos Primitivos Suportados

* `int`: Números inteiros (ex.: `10`, `42`).
* `float`: Números de ponto flutuante (ex.: `1500.50`). Aceita coerção implícita de `int`.
* `string`: Cadeias de caracteres delimitadas por aspas duplas (ex.: `"Ana Silva"`). Suporta concatenação com `+`.
* `bool`: Valores lógicos (`true` ou `false`).

### Comandos Nativos do Domínio

* `schema <id> = make_schema("<nome_tabela>", <tipo> <coluna>, ...);`: Define o contrato estrutural de uma entidade no escopo global.
* `emit(<schema_id>, <expr1>, <expr2>, ...);`: Gera e registra uma nova linha/objeto validado contra os tipos definidos no schema.
* `fake_name()`: Retorna uma `string` com nome e sobrenome aleatórios.
* `fake_email()`: Retorna uma `string` com endereço de e-mail sintético.
* `fake_bool()`: Retorna um `bool` aleatório (`true` ou `false`).
* `fake_int(min, max)`: Retorna um `int` aleatório no intervalo fechado `[min, max]`.
* `fake_float(min, max)`: Retorna um `float` aleatório no intervalo `[min, max]` arredondado para duas casas decimais.

### Gramática ANTLR v4 (`MockForge.g4`)

```antlr
grammar MockForge;

program     : statement* EOF ;

statement   : schemaDecl
            | varDecl
            | assignment
            | ifStmt
            | forStmt
            | emitStmt
            ;

schemaDecl  : 'schema' ID '=' 'make_schema' '(' STRING (',' fieldDef)+ ')' ';' ;
fieldDef    : TYPE ID ;

varDecl     : TYPE ID '=' expr ';' ;
assignment  : ID '=' expr ';' ;

ifStmt      : 'if' '(' expr ')' block ('else' block)? ;
forStmt     : 'for' '(' forInit expr ';' forStep ')' block ;

forInit     : TYPE ID '=' expr ';'   # ForInitDecl
            | ID '=' expr ';'        # ForInitAssign
            ;

forStep     : ID '=' expr ;
emitStmt    : 'emit' '(' ID (',' expr)+ ')' ';' ;
block       : '{' statement+ '}' ;

expr        : LEFT=expr op=('*'|'/'|'%') RIGHT=expr                   # MulDivExpr
            | LEFT=expr op=('+'|'-') RIGHT=expr                       # AddSubExpr
            | LEFT=expr op=('=='|'!='|'<'|'>'|'<='|'>=') RIGHT=expr   # RelExpr
            | nativeFunc                                              # NativeCallExpr
            | '(' expr ')'                                            # ParenExpr
            | INT                                                     # IntLiteral
            | FLOAT                                                   # FloatLiteral
            | STRING                                                  # StringLiteral
            | BOOL                                                    # BoolLiteral
            | ID                                                      # VarRef
            ;

nativeFunc  : 'fake_name' '(' ')'                             # FakeName
            | 'fake_email' '(' ')'                            # FakeEmail
            | 'fake_bool' '(' ')'                             # FakeBool
            | 'fake_int' '(' expr ',' expr ')'                # FakeInt
            | 'fake_float' '(' expr ',' expr ')'              # FakeFloat
            ;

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

ID          : [a-zA-Z_][a-zA-Z0-9_]* ;
FLOAT       : [0-9]+ '.' [0-9]+ ;
INT         : [0-9]+ ;
STRING      : '"' (~["\\\r\n] | '\\' .)* '"' ;

WS          : [ \t\r\n]+ -> skip ;
COMMENT     : '//' ~[\r\n]* -> skip ;
BLOCK_COMMENT : '/*' .*? '*/' -> skip ;
```

## 3. Como Compilar e Executar

### Pré-requisitos

* **Java JDK 17+**
* **Maven Wrapper (`./mvnw`)** incluso no repositório

### Compilando e Executando

Na raiz do repositório, utilize o Maven Wrapper para gerar as classes do ANTLR v4, empacotar o `compiler.jar` e executar a CLI informando o arquivo de entrada (`-i`) e o destino de saída (`-o`):

##### Compilar o projeto
```bash
./mvnw clean package
```

##### Gerar saída em JSON
```bash
java -jar target/compiler.jar -v -i tests/valid_users.mf -o output.json
```

##### Gerar saída em SQL (CREATE TABLE + INSERT INTO)
```bash
java -jar target/compiler.jar -v -i tests/valid_users.mf -o seed.sql
```

*(Nota: no Windows, substitua `./mvnw` por `mvnw.cmd`.)*

### Opções da CLI

* `-i <arquivo>`: Caminho do arquivo de código-fonte na DSL MockForge (ex.: `tests/valid_users.mf`).
* `-o <arquivo>`: Caminho do arquivo de saída gerado (suporta extensões `.json` ou `.sql`).
* `-v`: Ativa o modo verboso (*verbose*), exibindo detalhes das etapas de compilação e execução.

## 4. Exemplo de Uso

### Entrada (`tests/valid_users.mf`)

```text
schema usuarios = make_schema("usuarios", int id, string nome, string email, float saldo, bool vip);

int total = 3;
float bonus = 250.0;

for (int i = 1; i <= total; i = i + 1) {
    string nome_gerado = fake_name();
    string email_gerado = fake_email();
    float saldo_inicial = fake_float(100.0, 2000.0);
    bool eh_vip = fake_bool();

    if (i % 2 == 0) {
        eh_vip = true;
        saldo_inicial = saldo_inicial + bonus;
    }

    emit(usuarios, i, nome_gerado, email_gerado, saldo_inicial, eh_vip);
}
```

### Saída Gerada (`seed.sql`)

```sql
CREATE TABLE usuarios (
    id INT,
    nome VARCHAR(255),
    email VARCHAR(255),
    saldo FLOAT,
    vip BOOLEAN
);

INSERT INTO usuarios (id, nome, email, saldo, vip) VALUES (1, 'Ana Silva', 'lucas.costa42@tech.io', 845.32, false);
INSERT INTO usuarios (id, nome, email, saldo, vip) VALUES (2, 'Bruno Lima', 'elena.souza19@gmail.com', 1620.15, true);
INSERT INTO usuarios (id, nome, email, saldo, vip) VALUES (3, 'Carla Pereira', 'diego.almeida88@outlook.com', 412.90, false);
```

## 5. Suíte de Casos de Teste

Os casos de teste localizados na pasta `tests/` validam tanto a geração correta quanto o tratamento de erros em cada fase do compilador:

| Arquivo | Categoria | Fase Validada | Comportamento Esperado |
| :--- | :--- | :--- | :--- |
| `tests/valid_users.mf` | Válido | Todas as fases | Gera 5 registros completos com condicionais e laço `for`. |
| `tests/valid_multi_schema.mf` | Válido | Semântica / Backend | Exporta múltiplas tabelas/arrays (`produtos` e `pedidos`). |
| `tests/error_lexical.mf` | Inválido | Análise Léxica | Rejeita o caractere inválido `@` indicando a linha exata. |
| `tests/error_syntactic.mf` | Inválido | Análise Sintática | Detecta ausência de `;` antes da estrutura `if`. |
| `tests/error_semantic_schema_type.mf` | Inválido | Análise Semântica | Lança `SemanticException` ao passar `STRING` onde o schema exige `INT`. |
| `tests/error_semantic_scope.mf` | Inválido | Análise Semântica | Lança `SemanticException` ao acessar variável local do `for` fora do bloco. |
| `tests/error_semantic_operation.mf` | Inválido | Análise Semântica | Lança `SemanticException` na soma inválida entre `STRING` e `INT`. |