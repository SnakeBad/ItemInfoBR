package br.com.iteminfobr;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.SuspiciousStewMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;

public final class ItemInfoBR extends JavaPlugin implements CommandExecutor {

    private static final Map<String, String> MATERIAIS = new HashMap<>();
    private static final Map<String, String> ENCANTAMENTOS = new HashMap<>();
    // IDs históricos publicados pelo Minecraft ID List (formato numérico + metadata).
    private static final Map<String, String> IDS_NUMERICOS = new HashMap<>();

    @Override
    public void onEnable() {
        carregarTraducoes();
        carregarIdsNumericos();

        if (getCommand("iteminfo") == null) {
            getLogger().severe("O comando iteminfo não foi declarado no plugin.yml!");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        getCommand("iteminfo").setExecutor(this);
        getLogger().info("ItemInfoBR habilitado!");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "Este comando só pode ser usado por um jogador.");
            return true;
        }

        if (!player.hasPermission("iteminfobr.use")) {
            player.sendMessage(ChatColor.RED + "Você não tem permissão para usar este comando.");
            return true;
        }

        ItemStack item = player.getInventory().getItemInMainHand();

        if (item.getType().isAir()) {
            player.sendMessage(ChatColor.RED + "Você precisa segurar um item na mão principal!");
            return true;
        }

        mostrarInformacoes(player, item);
        return true;
    }

    private void mostrarInformacoes(Player player, ItemStack item) {
        Material material = item.getType();
        ItemMeta meta = item.getItemMeta();

        String nome = MATERIAIS.getOrDefault(material.name(), traduzirMaterialFallback(material));
        if (meta != null && meta.hasDisplayName()) {
            nome = ChatColor.stripColor(meta.getDisplayName());
        }

        // Nome e identificadores do item: não consultam atributos do jogador.
        player.sendMessage(ChatColor.GOLD + "Nome: " + ChatColor.WHITE + nome);
        player.sendMessage(ChatColor.GOLD + "Name ID: " + ChatColor.WHITE + material.getKey());

        String numberId;
        synchronized (IDS_NUMERICOS) {
            numberId = IDS_NUMERICOS.get(material.getKey().toString());
        }
        player.sendMessage(ChatColor.GOLD + "Number ID: " + ChatColor.WHITE
                + (numberId != null ? numberId : "Não listado no Minecraft ID List"));

        player.sendMessage(ChatColor.GOLD + "Desgaste: " + ChatColor.WHITE
                + calcularDesgaste(item, meta));

        // Propriedades fixas do alimento, sem ler fome, vida ou saturação do jogador.
        if (material.isEdible()) {
            player.sendMessage(ChatColor.GOLD + "Fome restaurada: " + ChatColor.WHITE
                    + calcularRegeneracao(material));
            player.sendMessage(ChatColor.GOLD + "Saturação: " + ChatColor.WHITE
                    + formatarDecimal(calcularSaturacao(material)) + " pontos");
            player.sendMessage(ChatColor.GOLD + "Tempo de regeneração: " + ChatColor.WHITE
                    + "Não definido pelo item");
        }

        mostrarEncantamentosEEfeitos(player, item, meta);
    }

    private void mostrarEncantamentosEEfeitos(Player player, ItemStack item, ItemMeta meta) {
        StringBuilder linha = new StringBuilder();

        item.getEnchantments().entrySet().stream()
                .sorted((a, b) -> a.getKey().getKey().toString()
                        .compareTo(b.getKey().getKey().toString()))
                .forEach(entry -> {
                    if (!linha.isEmpty()) linha.append(", ");
                    linha.append(entry.getKey().getKey())
                            .append(" ").append(algarismoRomano(entry.getValue()));
                });

        // Efeitos próprios do alimento. Não dependem do estado atual do jogador.
        Map<String, String> efeitos = obterEfeitosDoAlimento(item, meta);
        for (Map.Entry<String, String> efeito : efeitos.entrySet()) {
            if (!linha.isEmpty()) linha.append("; ");
            linha.append(efeito.getKey()).append(" (").append(efeito.getValue()).append(")");
        }

        player.sendMessage(ChatColor.GOLD + "Encantamentos/Efeitos: " + ChatColor.WHITE
                + (linha.isEmpty()
                ? "Este item não possui encantamentos ou efeitos especiais."
                : linha));

        Map<String, String> efeitosColaterais = obterEfeitosColaterais(item, meta);
        if (!efeitosColaterais.isEmpty()) {
            player.sendMessage(ChatColor.RED + "Efeitos colaterais:");
            for (Map.Entry<String, String> efeito : efeitosColaterais.entrySet()) {
                player.sendMessage(ChatColor.RED + "- " + ChatColor.WHITE
                        + efeito.getKey() + " (" + efeito.getValue() + ")");
            }
        }
    }

    /** Efeitos negativos aplicados pelo consumo do alimento na Java Edition. */
    private Map<String, String> obterEfeitosColaterais(ItemStack item, ItemMeta meta) {
        Map<String, String> efeitos = new java.util.LinkedHashMap<>();
        switch (item.getType()) {
            case ROTTEN_FLESH -> efeitos.put("Fome I", "30 segundos; 80% de chance");
            case CHICKEN -> efeitos.put("Fome I", "30 segundos; 30% de chance");
            case POISONOUS_POTATO -> efeitos.put("Veneno I", "5 segundos; 60% de chance");
            case SPIDER_EYE -> efeitos.put("Veneno I", "5 segundos; garantido");
            case PUFFERFISH -> {
                efeitos.put("Fome III", "15 segundos; garantido");
                efeitos.put("Náusea", "15 segundos; garantido");
                efeitos.put("Veneno II", "60 segundos; garantido");
            }
            default -> { }
        }

        // Algumas flores fazem o ensopado suspeito aplicar efeitos negativos.
        if (meta instanceof SuspiciousStewMeta stewMeta) {
            for (PotionEffect efeito : stewMeta.getCustomEffects()) {
                String id = efeito.getType().getKey().getKey();
                String nome = switch (id) {
                    case "blindness" -> "Cegueira";
                    case "poison" -> "Veneno";
                    case "weakness" -> "Fraqueza";
                    case "wither" -> "Wither";
                    case "nausea" -> "Náusea";
                    default -> null;
                };
                if (nome != null) {
                    String nivel = efeito.getAmplifier() > 0
                            ? " " + algarismoRomano(efeito.getAmplifier() + 1) : "";
                    efeitos.put(nome + nivel, formatarDuracao(efeito.getDuration()));
                }
            }
        }
        return efeitos;
    }

    private Map<String, String> obterEfeitosDoAlimento(ItemStack item, ItemMeta meta) {
        Map<String, String> efeitos = new java.util.LinkedHashMap<>();
        Material material = item.getType();

        // Efeitos padrão das maçãs douradas no Minecraft Java.
        if (material == Material.GOLDEN_APPLE) {
            efeitos.put("minecraft:regeneration II", "5 segundos");
            efeitos.put("minecraft:absorption I", "2 minutos");
        } else if (material == Material.ENCHANTED_GOLDEN_APPLE) {
            efeitos.put("minecraft:regeneration II", "20 segundos");
            efeitos.put("minecraft:absorption IV", "2 minutos");
            efeitos.put("minecraft:resistance I", "5 minutos");
            efeitos.put("minecraft:fire_resistance I", "5 minutos");
        }

        // Ensopado suspeito pode armazenar efeitos diferentes conforme a flor usada.
        if (meta instanceof SuspiciousStewMeta stewMeta) {
            for (PotionEffect efeito : stewMeta.getCustomEffects()) {
                String id = efeito.getType().getKey().toString();
                String nivel = algarismoRomano(efeito.getAmplifier() + 1);
                efeitos.put(id + " " + nivel, formatarDuracao(efeito.getDuration()));
            }
        }
        return efeitos;
    }

    private String formatarDuracao(int ticks) {
        double segundos = ticks / 20.0;
        return formatarDecimal(segundos) + " segundos";
    }

    private String calcularRegeneracao(Material material) {
        int pontos = obterPontosDeFome(material);
        if (pontos < 0) return "Valor não definido para este alimento";
        int porcentagem = (int) Math.round(pontos * 100.0 / 20.0);
        return pontos + "/20 pontos (" + porcentagem + "%)";
    }

    private int obterPontosDeFome(Material material) {
        return switch (material) {
            case APPLE, CHORUS_FRUIT, GOLDEN_APPLE, ENCHANTED_GOLDEN_APPLE -> 4;
            case BAKED_POTATO, BREAD, COOKED_COD, COOKED_RABBIT -> 5;
            case BEETROOT, DRIED_KELP, POISONOUS_POTATO, POTATO, PUFFERFISH -> 1;
            case BEETROOT_SOUP, MUSHROOM_STEW, SUSPICIOUS_STEW -> 6;
            case CARROT -> 3;
            case COOKED_CHICKEN, COOKED_MUTTON, COOKED_SALMON -> 6;
            case COOKED_PORKCHOP, PUMPKIN_PIE -> 8;
            case COOKIE, GLOW_BERRIES, SWEET_BERRIES, MELON_SLICE -> 2;
            case GOLDEN_CARROT, HONEY_BOTTLE -> 6;
            case RABBIT_STEW -> 10;
            case BEEF, RABBIT, PORKCHOP -> 3;
            case CHICKEN, COD, MUTTON, SALMON, TROPICAL_FISH -> 2;
            case ROTTEN_FLESH -> 4;
            case SPIDER_EYE -> 2;
            default -> -1;
        };
    }

    /** Saturação fixa concedida pelo alimento, independente do jogador. */
    private double calcularSaturacao(Material material) {
        return switch (material) {
            case APPLE, CHORUS_FRUIT -> 2.4;
            case GOLDEN_APPLE, ENCHANTED_GOLDEN_APPLE -> 9.6;
            case BAKED_POTATO, BREAD, COOKED_COD, COOKED_RABBIT -> 6.0;
            case BEETROOT, POTATO -> 1.2;
            case BEETROOT_SOUP, MUSHROOM_STEW, SUSPICIOUS_STEW -> 7.2;
            case CARROT -> 3.6;
            case COOKED_CHICKEN -> 7.2;
            case COOKED_MUTTON, COOKED_SALMON -> 9.6;
            case COOKED_PORKCHOP -> 12.8;
            case COOKIE, GLOW_BERRIES, SWEET_BERRIES -> 0.4;
            case DRIED_KELP -> 0.2;
            case MELON_SLICE -> 1.2;
            case GOLDEN_CARROT -> 14.4;
            case HONEY_BOTTLE -> 1.2;
            case PUMPKIN_PIE -> 4.8;
            case RABBIT_STEW -> 12.0;
            case BEEF, RABBIT, PORKCHOP -> 1.8;
            case CHICKEN, MUTTON -> 1.2;
            case COD, SALMON -> 0.4;
            case TROPICAL_FISH, PUFFERFISH -> 0.2;
            case ROTTEN_FLESH -> 0.8;
            case SPIDER_EYE -> 3.2;
            case POISONOUS_POTATO -> 0.6;
            default -> 0.0;
        };
    }

    private String formatarDecimal(double valor) {
        return String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f", valor)
                .replace(",0", "");
    }

    private String calcularDesgaste(ItemStack item, ItemMeta meta) {
        int durabilidadeMaxima = item.getType().getMaxDurability();
        if (durabilidadeMaxima <= 0 || !(meta instanceof Damageable damageable)) {
            return "Não aplicável (item sem durabilidade)";
        }
        if (meta.isUnbreakable()) {
            return "0% (indestrutível)";
        }
        int dano = Math.max(0, damageable.getDamage());
        int porcentagem = (int) Math.round((dano * 100.0) / durabilidadeMaxima);
        porcentagem = Math.min(100, porcentagem);
        return porcentagem + "%";
    }

    /**
     * Carrega os IDs históricos do YAML local.
     *
     * Formato recomendado:
     * itens:
     *   - number-id: 1
     *     metadata: 1
     *     nome: Granite
     *     name-id: stone
     *     modern-name-id: minecraft:granite
     *
     * "name-id" preserva o text id legado publicado pela fonte.
     * "modern-name-id" liga a linha ao Material usado atualmente pelo Paper.
     * A metadata é mantida para não perder as variantes históricas.
     */
    private void carregarIdsNumericos() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().severe("Não foi possível criar a pasta de dados do ItemInfoBR.");
            return;
        }

        java.io.File arquivo = new java.io.File(getDataFolder(), "ids-numericos.yml");
        if (!arquivo.exists()) {
            saveResource("ids-numericos.yml", false);
        }

        org.bukkit.configuration.file.YamlConfiguration config =
                org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(arquivo);

        synchronized (IDS_NUMERICOS) {
            IDS_NUMERICOS.clear();

            // Novo formato: lista completa, preservando ID numérico e metadata.
            java.util.List<java.util.Map<?, ?>> itens = config.getMapList("itens");
            for (java.util.Map<?, ?> registro : itens) {
                Object idObj = registro.get("number-id");
                if (idObj == null) {
                    getLogger().warning("Registro ignorado em ids-numericos.yml: falta number-id.");
                    continue;
                }

                String modernId = valorYaml(registro.get("modern-name-id"));
                if (modernId.isEmpty()) {
                    // Compatibilidade: tenta usar name-id quando ele já for um ID moderno.
                    modernId = valorYaml(registro.get("name-id"));
                    if (!modernId.isEmpty() && !modernId.contains(":")) {
                        modernId = "minecraft:" + modernId;
                    }
                }

                if (modernId.isEmpty()) {
                    getLogger().warning("Registro ignorado: informe modern-name-id ou name-id.");
                    continue;
                }

                String numero = String.valueOf(idObj).trim();
                String metadata = valorYaml(registro.get("metadata"));
                if (metadata.isEmpty()) metadata = "0";

                String valor = numero;
                try {
                    int metaValor = Integer.parseInt(metadata);
                    if (metaValor != 0) valor += ":" + metaValor;
                } catch (NumberFormatException ex) {
                    getLogger().warning("Metadata inválida para " + modernId + ": " + metadata);
                    continue;
                }

                // Para variantes separadas, cada Material moderno deve ter sua própria chave.
                IDS_NUMERICOS.putIfAbsent(modernId, valor);
            }

            // Compatibilidade com arquivos antigos no formato ids: Name ID -> valor.
            org.bukkit.configuration.ConfigurationSection secao =
                    config.getConfigurationSection("ids");
            if (secao != null) {
                for (String chave : secao.getKeys(false)) {
                    String valor = secao.getString(chave, "").trim();
                    if (!valor.isEmpty()) {
                        String chaveNormalizada = chave.contains(":") ? chave : "minecraft:" + chave;
                        IDS_NUMERICOS.putIfAbsent(chaveNormalizada, valor);
                    }
                }
            }
        }

        getLogger().info("IDs numéricos carregados de ids-numericos.yml: "
                + IDS_NUMERICOS.size() + " identificadores.");
    }

    private String valorYaml(Object valor) {
        return valor == null ? "" : String.valueOf(valor).trim();
    }

    private String traduzirMaterialFallback(Material material) {
        String nome = material.name().toLowerCase().replace('_', ' ');
        StringBuilder resultado = new StringBuilder();
        for (String palavra : nome.split(" ")) {
            if (!resultado.isEmpty()) resultado.append(" ");
            resultado.append(Character.toUpperCase(palavra.charAt(0))).append(palavra.substring(1));
        }
        return resultado.toString();
    }

    private String traduzirEncantamentoFallback(String id) {
        String[] partes = id.replace('_', ' ').split(" ");
        StringBuilder resultado = new StringBuilder();
        for (String parte : partes) {
            if (!resultado.isEmpty()) resultado.append(" ");
            resultado.append(Character.toUpperCase(parte.charAt(0))).append(parte.substring(1));
        }
        return resultado.toString();
    }

    private String algarismoRomano(int numero) {
        if (numero <= 0) return String.valueOf(numero);
        int[] valores = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] simbolos = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder romano = new StringBuilder();
        for (int i = 0; i < valores.length; i++) {
            while (numero >= valores[i]) {
                romano.append(simbolos[i]);
                numero -= valores[i];
            }
        }
        return romano.toString();
    }

    private void carregarTraducoes() {
        // Materiais comuns. A lista será ampliada nas próximas etapas.
        MATERIAIS.put("DIAMOND_SWORD", "Espada de Diamante");
        MATERIAIS.put("NETHERITE_SWORD", "Espada de Netherita");
        MATERIAIS.put("IRON_SWORD", "Espada de Ferro");
        MATERIAIS.put("GOLDEN_SWORD", "Espada de Ouro");
        MATERIAIS.put("WOODEN_SWORD", "Espada de Madeira");
        MATERIAIS.put("STONE_SWORD", "Espada de Pedra");
        MATERIAIS.put("DIAMOND_PICKAXE", "Picareta de Diamante");
        MATERIAIS.put("NETHERITE_PICKAXE", "Picareta de Netherita");
        MATERIAIS.put("IRON_PICKAXE", "Picareta de Ferro");
        MATERIAIS.put("DIAMOND_AXE", "Machado de Diamante");
        MATERIAIS.put("DIAMOND_SHOVEL", "Pá de Diamante");
        MATERIAIS.put("DIAMOND_HOE", "Enxada de Diamante");
        MATERIAIS.put("DIAMOND_HELMET", "Capacete de Diamante");
        MATERIAIS.put("DIAMOND_CHESTPLATE", "Peitoral de Diamante");
        MATERIAIS.put("DIAMOND_LEGGINGS", "Calças de Diamante");
        MATERIAIS.put("DIAMOND_BOOTS", "Botas de Diamante");
        MATERIAIS.put("NETHERITE_HELMET", "Capacete de Netherita");
        MATERIAIS.put("NETHERITE_CHESTPLATE", "Peitoral de Netherita");
        MATERIAIS.put("NETHERITE_LEGGINGS", "Calças de Netherita");
        MATERIAIS.put("NETHERITE_BOOTS", "Botas de Netherita");
        MATERIAIS.put("BOW", "Arco");
        MATERIAIS.put("CROSSBOW", "Besta");
        MATERIAIS.put("TRIDENT", "Tridente");
        MATERIAIS.put("SHIELD", "Escudo");
        MATERIAIS.put("ELYTRA", "Élitros");
        MATERIAIS.put("TOTEM_OF_UNDYING", "Totem da Imortalidade");
        MATERIAIS.put("GOLDEN_APPLE", "Maçã Dourada");
        MATERIAIS.put("ENCHANTED_GOLDEN_APPLE", "Maçã Dourada Encantada");
        MATERIAIS.put("ENDER_PEARL", "Pérola do End");
        MATERIAIS.put("DIAMOND", "Diamante");
        MATERIAIS.put("EMERALD", "Esmeralda");
        MATERIAIS.put("NETHERITE_INGOT", "Barra de Netherita");
        MATERIAIS.put("BOOK", "Livro");
        MATERIAIS.put("ENCHANTED_BOOK", "Livro Encantado");
        MATERIAIS.put("APPLE", "Maçã");
        MATERIAIS.put("GOLD_INGOT", "Barra de Ouro");
        MATERIAIS.put("IRON_INGOT", "Barra de Ferro");
        MATERIAIS.put("COAL", "Carvão");
        MATERIAIS.put("OBSIDIAN", "Obsidiana");
        MATERIAIS.put("ENDER_CHEST", "Baú do End");
        MATERIAIS.put("CHEST", "Baú");
        MATERIAIS.put("CRAFTING_TABLE", "Bancada de Trabalho");
        MATERIAIS.put("FURNACE", "Fornalha");
        MATERIAIS.put("EXPERIENCE_BOTTLE", "Frasco de Experiência");
        MATERIAIS.put("FIREWORK_ROCKET", "Fogo de Artifício");
        MATERIAIS.put("MACE", "Maça");

        // Encantamentos vanilla, incluindo os adicionados na versão 1.21.
        ENCANTAMENTOS.put("protection", "Proteção");
        ENCANTAMENTOS.put("fire_protection", "Proteção contra Fogo");
        ENCANTAMENTOS.put("feather_falling", "Queda Suave");
        ENCANTAMENTOS.put("blast_protection", "Proteção contra Explosões");
        ENCANTAMENTOS.put("projectile_protection", "Proteção contra Projéteis");
        ENCANTAMENTOS.put("thorns", "Espinhos");
        ENCANTAMENTOS.put("respiration", "Respiração");
        ENCANTAMENTOS.put("depth_strider", "Passos Profundos");
        ENCANTAMENTOS.put("aqua_affinity", "Afinidade Aquática");
        ENCANTAMENTOS.put("sharpness", "Afiação");
        ENCANTAMENTOS.put("smite", "Julgamento");
        ENCANTAMENTOS.put("bane_of_arthropods", "Ruína dos Artrópodes");
        ENCANTAMENTOS.put("knockback", "Repulsão");
        ENCANTAMENTOS.put("fire_aspect", "Aspecto Flamejante");
        ENCANTAMENTOS.put("looting", "Pilhagem");
        ENCANTAMENTOS.put("sweeping_edge", "Alcance");
        ENCANTAMENTOS.put("efficiency", "Eficiência");
        ENCANTAMENTOS.put("silk_touch", "Toque Suave");
        ENCANTAMENTOS.put("unbreaking", "Inquebrável");
        ENCANTAMENTOS.put("fortune", "Fortuna");
        ENCANTAMENTOS.put("power", "Força");
        ENCANTAMENTOS.put("punch", "Impacto");
        ENCANTAMENTOS.put("flame", "Chama");
        ENCANTAMENTOS.put("infinity", "Infinidade");
        ENCANTAMENTOS.put("luck_of_the_sea", "Sorte do Mar");
        ENCANTAMENTOS.put("lure", "Isca");
        ENCANTAMENTOS.put("loyalty", "Lealdade");
        ENCANTAMENTOS.put("impaling", "Penetração");
        ENCANTAMENTOS.put("riptide", "Correnteza");
        ENCANTAMENTOS.put("channeling", "Condutividade");
        ENCANTAMENTOS.put("multishot", "Tiro Múltiplo");
        ENCANTAMENTOS.put("quick_charge", "Carga Rápida");
        ENCANTAMENTOS.put("piercing", "Perfuração");
        ENCANTAMENTOS.put("mending", "Remendo");
        ENCANTAMENTOS.put("vanishing_curse", "Maldição do Desaparecimento");
        ENCANTAMENTOS.put("binding_curse", "Maldição da Ligação");
        ENCANTAMENTOS.put("soul_speed", "Velocidade das Almas");
        ENCANTAMENTOS.put("swift_sneak", "Furtividade Veloz");
        ENCANTAMENTOS.put("density", "Densidade");
        ENCANTAMENTOS.put("breach", "Rompimento");
        ENCANTAMENTOS.put("wind_burst", "Rajada de Vento");
    }
}
