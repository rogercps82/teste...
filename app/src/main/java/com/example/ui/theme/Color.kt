package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// AUTOVEX 2.0 — IDENTIDADE INDUSTRIAL AUTOMOTIVA (FIBRA DE CARBONO + AÇO ESCOVADO 3D)
// Substrato escuro de fibra de carbono e grafite técnico com alto contraste de metal escovado
val ObsidianBlack = Color(0xFF0A0C10)        // Base profunda fibra de carbono escura
val GraphiteDark = Color(0xFF0D1117)         // Leito escuro opaco para cavidades em baixo-relevo
val GraphiteSurface = Color(0xFF171C24)      // Superfície estrutural grafite industrial
val TitaniumCard = Color(0xFF212731)         // Corpo base de card em aço escovado chumbo 3D
val TitaniumCardElevated = Color(0xFF2D3542) // Superfície elevada em aço escovado chumbo
val BrushedMetalLight = Color(0xFF3E4855)    // Estrutura metálica secundária / chanfro iluminado
val BrushedMetalBorder = Color(0xFF7B8A9C)   // Borda metálica usinada de aço escovado
val SteelHighlight = Color(0xFFF0F5FB)       // Catchlight metálico superior de alto contraste
val TitaniumWhite = Color(0xFFFFFFFF)        // Branco técnico de máxima legibilidade

// Camadas de acabamento metálico preservadas para compatibilidade de tokens
val GlassSmokedTop = Color(0xFF38424F)       // Topo iluminado de chapa de aço escovado chumbo
val GlassSmokedMid = Color(0xFF242B35)       // Núcleo sólido de metal escovado chumbo
val GlassSmokedBottom = Color(0xFF161B23)    // Base sombreada de placa metálica chumbo
val GlassSpecularWhite = Color(0xFFF0F6FC)   // Reflexo metálico frio controlado
val CarbonBase = Color(0xFF0B0D11)           // Base estrutural fibra de carbono
val CarbonWeaveLight = Color(0xFF1D232C)     // Trama iluminada da fibra de carbono
val CarbonWeaveDark = Color(0xFF07090C)      // Sulco profundo da fibra de carbono
val TitaniumBevelBright = Color(0xFFE5EDF6)  // Quina superior chanfrada de metal usinado

// Paleta industrial de suporte (nomes preservados para compatibilidade retroativa sem vidro translúcido)
val LiquidDeepBlue = Color(0xFF28303B)       // Aço escovado médio
val LiquidDeepBlueLight = Color(0xFF3D4857)  // Aço escovado claro
val LiquidDeepBlueDark = Color(0xFF090C11)   // Leito escavado em baixo-relevo
val LiquidCyan = Color(0xFF10DCE8)           // Ciano técnico elétrico (GNV / telemetria)
val LiquidCyanBright = Color(0xFF7AF6FF)     // Realce ciano luminoso
val LiquidViolet = Color(0xFFB37EEB)         // Lilás seletivo vibrante (Outros combustíveis)
val LiquidVioletDeep = Color(0xFF523475)     // Base escura lilás industrial
val LiquidCrystalRim = Color(0xFFE8EFF7)     // Filete de borda metálica clara
val LiquidModalSurface = Color(0xF7181D25)   // Superfície opaca industrial para modais

// Tokens preservados para compatibilidade semântica com componentes existentes
val DarkGrayMetal = Color(0xFF212731)
val DarkGrayMetalLight = Color(0xFF343E4B)
val DarkGrayMetalDark = Color(0xFF10141B)
val DarkGrayAccent = Color(0xFFB8C1C9)
val DarkGrayGlow = Color(0xFFB8C1C9)
val DarkGraySpecular = SteelHighlight

// Acentos industriais principais — mais vívidos e luminosos
val IndustrialOrange = Color(0xFFFF7D00)       // Laranja automotivo luminoso (destaque padrão)
val IndustrialOrangeBright = Color(0xFFFFBC4D) // Realce metálico quente luminoso
val IndustrialOrangeGlow = Color(0x5CFF7D00)   // Realce controlado de foco

val ElectricBlue = Color(0xFF1E98FF)           // Azul elétrico profundo
val ElectricBlueBright = Color(0xFF70C2FF)     // Azul luminoso para realces

val NeonCyan = LiquidCyan                      // Ciano técnico elétrico
val NeonCyanBright = LiquidCyanBright          // Realce ciano luminoso
val NeonCyanGlow = Color(0x4D10DCE8)           // Contorno técnico controlado
val NeonCyanDim = Color(0xFF5FC6D0)            // Ciano técnico secundário

// Paleta semântica vibrante de telemetria e status (independente da cor do combustível)
val StatusGreen = Color(0xFF22E27C)            // Verde luminoso, vivo e energético
val StatusAmber = Color(0xFFFFBC1C)            // Amarelo/âmbar vívido e luminoso
val StatusRed = Color(0xFFFF3854)              // Vermelho intenso e expressivo

// EXCEÇÃO SEMÂNTICA OBRIGATÓRIA — MANUTENÇÃO CORRETIVA (Fundo vermelho claro + Texto vermelho escuro)
val CorrectiveBgLightRed = Color(0xF8FFDCE1)      // Superfície vermelho claro de altíssima legibilidade
val CorrectiveBgLightRedSoft = Color(0xEEFFE6EA)  // Variante suave para cards corretivos
val CorrectiveBorderRed = Color(0xFFFF3352)       // Borda vermelha intensa e nítida
val CorrectiveTextDarkRed = Color(0xFF800314)     // Vermelho escuro de alto contraste (único texto não-branco)
val CorrectiveSubtextDarkRed = Color(0xFFA31428)  // Vermelho escuro secundário para subtítulos corretivos

// PADRÃO GLOBAL DE TIPOGRAFIA INDUSTRIAL (Alto contraste sobre aço escovado e cavidades escuras)
val TextPrimary = Color(0xFFFFFFFF)          // Branco puro de máxima nitidez e leitura
val TextSecondary = Color(0xFFD7E0EB)        // Prata claro nítido para subtítulos e descrições
val TextMuted = Color(0xFFA8B4C2)            // Aço claro para rótulos técnicos
val TextSubtle = Color(0xFF8692A0)           // Aço neutro para metadados secundários
