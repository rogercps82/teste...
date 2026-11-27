package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// AUTOVEX 2.0 — IDENTIDADE INDUSTRIAL AUTOMOTIVA (SPORT DARK BRUSHED STEEL + 3D CARBON FIBER)
// Substrato escuro de fibra de carbono 3D e aço escovado grafite escuro de alto contraste
val ObsidianBlack = Color(0xFF07090C)        // Base profunda fibra de carbono escura
val GraphiteDark = Color(0xFF0A0D12)         // Leito escuro opaco para cavidades em baixo-relevo
val GraphiteSurface = Color(0xFF12161D)      // Superfície estrutural grafite escuro
val TitaniumCard = Color(0xFF1B212A)         // Corpo base de card em aço escovado grafite escuro 3D
val TitaniumCardElevated = Color(0xFF242C37) // Superfície elevada em aço escovado grafite
val BrushedMetalLight = Color(0xFF333C49)    // Estrutura metálica secundária / chanfro iluminado
val BrushedMetalBorder = Color(0xFF6B798B)   // Borda metálica usinada de aço escovado
val SteelHighlight = Color(0xFFEDF3FA)       // Catchlight metálico superior de alto contraste
val TitaniumWhite = Color(0xFFFFFFFF)        // Branco técnico de máxima legibilidade

// Camadas de acabamento metálico preservadas para compatibilidade de tokens
val GlassSmokedTop = Color(0xFF2A323E)       // Topo iluminado de chapa de aço escovado grafite
val GlassSmokedMid = Color(0xFF1B212A)       // Núcleo sólido de aço escovado grafite
val GlassSmokedBottom = Color(0xFF10141B)    // Base sombreada de placa metálica grafite
val GlassSpecularWhite = Color(0xFFEAF1F8)   // Reflexo metálico frio controlado
val CarbonBase = Color(0xFF06080B)           // Base estrutural fibra de carbono
val CarbonWeaveLight = Color(0xFF222A35)     // Trama iluminada da fibra de carbono 3D
val CarbonWeaveDark = Color(0xFF040608)      // Sulco profundo da fibra de carbono 3D
val TitaniumBevelBright = Color(0xFFE0E9F3)  // Quina superior chanfrada de metal usinado

// Paleta industrial de suporte (nomes preservados para compatibilidade retroativa)
val LiquidDeepBlue = Color(0xFF1F2630)       // Aço escovado grafite médio
val LiquidDeepBlueLight = Color(0xFF303A48)  // Aço escovado grafite claro
val LiquidDeepBlueDark = Color(0xFF070A0E)   // Leito escavado em baixo-relevo
val LiquidCyan = Color(0xFF10DCE8)           // Ciano técnico elétrico (GNV / telemetria)
val LiquidCyanBright = Color(0xFF7AF6FF)     // Realce ciano luminoso
val LiquidViolet = Color(0xFFB37EEB)         // Lilás seletivo vibrante (Outros combustíveis)
val LiquidVioletDeep = Color(0xFF523475)     // Base escura lilás industrial
val LiquidCrystalRim = Color(0xFFDCE6F2)     // Filete de borda metálica clara
val LiquidModalSurface = Color(0xF8131820)   // Superfície opaca industrial para modais

// Tokens preservados para compatibilidade semântica com componentes existentes
val DarkGrayMetal = Color(0xFF1A2029)
val DarkGrayMetalLight = Color(0xFF2B3340)
val DarkGrayMetalDark = Color(0xFF0C1016)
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
