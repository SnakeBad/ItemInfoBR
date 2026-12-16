# ItemInfoBR 26.3

Plugin para Paper Minecraft 26.3.

## Requisitos
- Java 25
- Maven 3.9+
- Servidor Paper 26.3

## Compilar
Na pasta do projeto, execute:

```bash
mvn clean package
```

O JAR será gerado em `target/ItemInfoBR-1.1.0.jar`.

## Instalar
1. Copie o JAR para a pasta `plugins` do servidor Paper.
2. Reinicie o servidor.
3. Segure um item na mão principal.
4. Execute `/iteminfo` (ou `/ii` / `/item`).

## Informações exibidas
1. Nome do item em português.
2. Name ID atual (`minecraft:nome_do_item`).
3. Number ID histórico, lido localmente de `plugins/ItemInfoBR/ids-numericos.yml`.
4. Porcentagem de desgaste da durabilidade.
5. Pontos de fome restaurados, somente quando o item for comestível.
6. IDs dos encantamentos e seus níveis.

## Arquivo externo de Number IDs
Na primeira inicialização, o plugin copia `ids-numericos.yml` para `plugins/ItemInfoBR/ids-numericos.yml`.
A partir daí, os Number IDs são lidos exclusivamente desse arquivo local. O plugin não faz download nem acessa o site durante a inicialização ou durante as consultas.

Para adicionar ou corrigir um item, edite a seção `ids` usando o Name ID moderno como chave. Exemplo:

```yaml
ids:
  "minecraft:rotten_flesh": "367"
  "minecraft:diamond_sword": "276"
  "minecraft:enchanted_golden_apple": "322:1"
```

Depois de editar, reinicie o servidor para recarregar os valores. Itens ausentes do arquivo serão exibidos como `Não listado no Minecraft ID List`.

Os números são IDs históricos da tabela Minecraft ID List (Java Edition anterior à 1.13), não IDs internos atuais.

## Importante sobre os números
O Minecraft ID List documenta IDs numéricos legados (a lista do site tem dados históricos, com copyright de 2018), não IDs internos atuais do Minecraft 26.3. Alguns materiais modernos não existiam nessa lista. Itens que compartilham um identificador antigo ou que usam metadata podem ter diferenças de representação; a Maçã Dourada Encantada é tratada como `322:1`.

## Comando e permissão
- `/iteminfo` — aliases `/ii`, `/item`
- `iteminfobr.use` — padrão: todos os jogadores.
- `iteminfobr.admin` — reservado para futuras funções administrativas.


## Consulta de desgaste
A consulta agora exibe a porcentagem de durabilidade já consumida do item. Itens sem durabilidade exibem “Não aplicável”; itens indestrutíveis exibem “0% (indestrutível)”.

Exemplo de consulta no chat:
```text
Nome: Espada de Diamante
Name ID: minecraft:diamond_sword
Number ID: 276
Desgaste: 25%
Encantamentos: minecraft:sharpness V, minecraft:unbreaking III
```


## Consulta de alimentos
Quando o item segurado for comestível, o plugin mostra os pontos de fome recuperados e o equivalente em barras (20 pontos = barra cheia). Itens que não são alimentos não exibem essa linha. Se um alimento for detectado como comestível, mas não tiver valor mapeado no código, será exibido `Valor não definido para este alimento`.

Exemplo com pão:
```text
Nome: Pão
Name ID: minecraft:bread
Number ID: 297
Desgaste: Não aplicável (item sem durabilidade)
Fome restaurada: +5 pontos (2,5 barras de fome)
Encantamentos: Este item não possui encantamentos.
```


## Propriedades dos alimentos

A consulta mostra apenas valores fixos do item, sem consultar a fome, vida ou saturação atual do jogador:

- **Regeneração:** pontos de fome concedidos pelo alimento, em escala de 0 a 20 e porcentagem.
- **Saturação:** pontos de saturação concedidos pelo alimento.
- **Tempo de regeneração:** informa que não é definido pelo item quando não existe um tempo próprio associado ao alimento.
- **Encantamentos/Efeitos:** lista encantamentos aplicados ao item e efeitos próprios conhecidos de alimentos, incluindo maçã dourada, maçã dourada encantada e efeitos configurados em ensopado suspeito.

Os valores de fome e saturação são propriedades padrão dos alimentos vanilla. Não representam o estado atual do jogador nem garantem uma quantidade fixa de vida recuperada.


## Arquivo de extensão
- `plugins/ItemInfoBR/ids-numericos.yml` — tabela editável de Number IDs; não exige recompilar o plugin.


## Catálogo YAML de Number IDs

O plugin lê `plugins/ItemInfoBR/ids-numericos.yml` localmente, sem baixar a tabela.

Formato:

```yaml
itens:
  - number-id: 1
    metadata: 1
    nome: "Granite"
    name-id: "stone"
    modern-name-id: "minecraft:granite"
```

- `number-id`: ID numérico histórico.
- `metadata`: variante histórica; quando diferente de zero, a consulta mostra `ID:metadata`.
- `name-id`: text ID original da tabela histórica.
- `modern-name-id`: identificador atual do Material no Paper, usado para localizar o item segurado.

O formato antigo `ids:` continua sendo aceito para compatibilidade.

## Efeitos colaterais de alimentos (Java Edition)

A consulta `/iteminfo` agora exibe uma seção separada `Efeitos colaterais` quando o item pode aplicar efeitos negativos ao ser consumido. A implementação informa efeito, nível, duração e chance quando aplicável:

- Carne podre: Fome I por 30 segundos (80% de chance).
- Frango cru: Fome I por 30 segundos (30% de chance).
- Batata venenosa: Veneno I por 5 segundos (60% de chance).
- Olho de aranha: Veneno I por 5 segundos (garantido).
- Baiacu: Fome III e Náusea por 15 segundos; Veneno II por 60 segundos.
- Ensopado suspeito: identifica efeitos negativos armazenados no próprio item (por exemplo, cegueira, veneno, fraqueza, wither e náusea).

A informação de fome restaurada também passou a usar o rótulo `Fome restaurada`, em vez de `Regeneração`.
