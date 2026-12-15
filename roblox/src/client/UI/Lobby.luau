-- Pantalla del lobby: elegir dificultad, jugar solo o reunirse en salas.
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local RunService = game:GetService("RunService")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Tema = require(Shared.Tema)
local Config = require(Shared.Config)
local Remotos = require(Shared.Remotos)
local Dificultades = require(Shared.Dificultades)
local Kit = require(script.Parent.Kit)
local Efectos = require(script.Parent.Efectos)
local Estado = require(script.Parent.Parent.Estado)
local Invitar = require(script.Parent.Parent.Invitar)

local C = Tema.Colores
local LobbyUI = {}

local gui, raiz = Kit.pantalla("Lobby", 10)
local elegida = Dificultades.porDefecto
local oculto = false

local function accion(nombre: string, datos: any?)
	local ok, mensaje = Remotos.funcion("AccionLobby"):InvokeServer(nombre, datos)
	if mensaje then
		Efectos.aviso(mensaje, if ok then C.Verde else C.Rojo)
	end
	return ok
end

-- ===== Título con arcoíris animado =====
local titulo = Kit.texto({
	Text = "🍝 " .. string.upper(Config.NOMBRE_JUEGO) .. " 🚐",
	Position = UDim2.fromOffset(190, 8),
	Size = UDim2.fromOffset(500, 62),
	GrosorBorde = 6,
	Parent = raiz,
})
local arcoiris = Kit.nuevo("UIGradient", {
	Color = ColorSequence.new({
		ColorSequenceKeypoint.new(0, C.Rojo),
		ColorSequenceKeypoint.new(0.2, C.Amarillo),
		ColorSequenceKeypoint.new(0.4, C.Lima),
		ColorSequenceKeypoint.new(0.6, C.Turquesa),
		ColorSequenceKeypoint.new(0.8, C.Morado),
		ColorSequenceKeypoint.new(1, C.Rosa),
	}),
	Parent = titulo,
})
RunService.RenderStepped:Connect(function()
	if gui.Enabled then
		arcoiris.Offset = Vector2.new(math.sin(os.clock() * 1.5) * 0.3, 0)
	end
end)

-- ===== Panel de dificultad =====
local panelDificultad = Kit.panel({
	Position = UDim2.fromOffset(24, 146),
	Size = UDim2.fromOffset(420, 556),
	Parent = raiz,
})
Kit.texto({
	Text = "1️⃣ Elige la dificultad",
	TextColor3 = C.Rosa,
	Position = UDim2.fromOffset(16, 12),
	Size = UDim2.new(1, -32, 0, 46),
	Parent = panelDificultad,
})
local tarjetasDificultad: { [string]: TextButton } = {}
for i, d in Dificultades.lista do
	local t = Kit.boton("", d.color, function()
		local sala = Estado.lobby and Estado.lobby.mia
		if sala and not sala.esAnfitrion then
			Efectos.aviso("👑 Solo el anfitrión cambia la dificultad", C.Naranja)
			return
		end
		elegida = d.id
		accion("dificultad", { dificultad = d.id })
		LobbyUI.dibujar()
	end, {
		Position = UDim2.fromOffset(18, 66 + (i - 1) * 120),
		Size = UDim2.new(1, -36, 0, 110),
		Parent = panelDificultad,
	})
	Kit.texto({ Text = d.emoji, Position = UDim2.fromOffset(4, 6), Size = UDim2.fromOffset(80, 80), ConBorde = false, Parent = t })
	Kit.texto({
		Text = d.nombre,
		Position = UDim2.fromOffset(92, 4),
		Size = UDim2.new(1, -100, 0, 44),
		TextXAlignment = Enum.TextXAlignment.Left,
		Parent = t,
	})
	Kit.texto({
		Text = d.descripcion,
		Position = UDim2.fromOffset(92, 50),
		Size = UDim2.new(1, -100, 0, 44),
		TextXAlignment = Enum.TextXAlignment.Left,
		TextWrapped = true,
		GrosorBorde = 2,
		Parent = t,
	})
	tarjetasDificultad[d.id] = t
end

-- ===== Panel de salas =====
local panelSalas = Kit.panel({
	Position = UDim2.fromOffset(464, 146),
	Size = UDim2.new(1, -488, 0, 556),
	Parent = raiz,
})
local tituloSalas = Kit.texto({
	Text = "2️⃣ ¡A jugar!",
	TextColor3 = C.Azul,
	Position = UDim2.fromOffset(16, 12),
	Size = UDim2.new(1, -32, 0, 46),
	Parent = panelSalas,
})
local cuerpo = Kit.nuevo("Frame", {
	BackgroundTransparency = 1,
	Position = UDim2.fromOffset(16, 66),
	Size = UDim2.new(1, -32, 1, -82),
	Parent = panelSalas,
})

-- Botón para esconder el menú y pasear por el lobby
local botonOcultar = Kit.boton("👀 Pasear", C.Turquesa, function()
	oculto = not oculto
	LobbyUI.dibujar()
end, { Position = UDim2.fromOffset(24, 64), Size = UDim2.fromOffset(150, 52), Parent = raiz })

local function dibujarSinSala(lobby)
	local izquierda = Kit.nuevo("Frame", {
		BackgroundTransparency = 1,
		Size = UDim2.new(0.5, -8, 1, 0),
		Parent = cuerpo,
	})
	Kit.lista(izquierda, 14, false, true)
	local jugar = Kit.boton("▶ ¡JUGAR SOLO!", C.Verde, function()
		accion("solo", { dificultad = elegida })
	end, { Size = UDim2.new(1, 0, 0, 100), LayoutOrder = 1, Parent = izquierda })
	Kit.latido(jugar)
	Kit.boton("🎉 Crear sala pública", C.Azul, function()
		accion("crear", { privada = false, dificultad = elegida })
	end, { Size = UDim2.new(1, 0, 0, 72), LayoutOrder = 2, Parent = izquierda })
	Kit.boton("🔒 Sala privada (amigos)", C.Morado, function()
		accion("crear", { privada = true, dificultad = elegida })
	end, { Size = UDim2.new(1, 0, 0, 72), LayoutOrder = 3, Parent = izquierda })
	Kit.texto({
		Text = "¿Tienes un código?",
		TextColor3 = C.Oscuro,
		ConBorde = false,
		Size = UDim2.new(1, 0, 0, 30),
		LayoutOrder = 4,
		Parent = izquierda,
	})
	local fila = Kit.nuevo("Frame", { BackgroundTransparency = 1, Size = UDim2.new(1, 0, 0, 66), LayoutOrder = 5, Parent = izquierda })
	local caja = Kit.nuevo("TextBox", {
		PlaceholderText = "1234",
		Text = "",
		Font = Tema.Fuente,
		TextScaled = true,
		TextColor3 = C.Oscuro,
		BackgroundColor3 = C.Blanco,
		Size = UDim2.new(0.55, -6, 1, 0),
		ClearTextOnFocus = false,
		Parent = fila,
	})
	Kit.esquinas(caja, 16)
	Kit.borde(caja, 4)
	Kit.margen(caja, 8)
	Kit.boton("Unirse", C.Naranja, function()
		accion("codigo", { codigo = caja.Text })
	end, { Position = UDim2.new(0.55, 6, 0, 0), Size = UDim2.new(0.45, -6, 1, 0), Parent = fila })

	local derecha = Kit.nuevo("Frame", {
		BackgroundColor3 = C.Blanco,
		Position = UDim2.new(0.5, 8, 0, 0),
		Size = UDim2.new(0.5, -8, 1, 0),
		Parent = cuerpo,
	})
	Kit.esquinas(derecha, 18)
	Kit.borde(derecha, 3, C.Azul)
	Kit.texto({
		Text = "🌍 Salas del servidor",
		TextColor3 = C.Azul,
		Position = UDim2.fromOffset(10, 8),
		Size = UDim2.new(1, -20, 0, 36),
		Parent = derecha,
	})
	local lista = Kit.nuevo("ScrollingFrame", {
		BackgroundTransparency = 1,
		BorderSizePixel = 0,
		Position = UDim2.fromOffset(10, 52),
		Size = UDim2.new(1, -20, 1, -62),
		AutomaticCanvasSize = Enum.AutomaticSize.Y,
		CanvasSize = UDim2.new(),
		ScrollBarThickness = 8,
		Parent = derecha,
	})
	Kit.lista(lista, 8)
	local salas = if lobby then lobby.salas else {}
	if #salas == 0 then
		Kit.texto({
			Text = "Aún no hay salas.\n¡Crea una y que se unan! 🎈",
			TextColor3 = C.Gris,
			ConBorde = false,
			TextWrapped = true,
			Size = UDim2.new(1, 0, 0, 90),
			Parent = lista,
		})
	end
	for i, s in salas do
		local d = Dificultades.porId[s.dificultad]
		local llena = s.jugadores >= s.max
		Kit.boton(
			`{d.emoji} {s.anfitrion}  ·  👥 {s.jugadores}/{s.max}`,
			if llena then C.Gris else d.color,
			if llena
				then nil
				else function()
					accion("unirse", { id = s.id })
				end,
			{ Size = UDim2.new(1, -12, 0, 60), LayoutOrder = i, Parent = lista }
		)
	end
end

local function dibujarSala(sala)
	local d = Dificultades.porId[sala.dificultad]
	local anfitrion = sala.miembros[1] and sala.miembros[1].nombre or "?"
	for _, m in sala.miembros do
		if m.anfitrion then
			anfitrion = m.nombre
		end
	end
	tituloSalas.Text = `🎉 Sala de {anfitrion}`
	Kit.lista(cuerpo, 10, false, true)
	if sala.privada then
		Kit.texto({
			Text = `🔒 Código: {sala.codigo}  ·  ¡Compártelo con tus amigos!`,
			TextColor3 = C.Morado,
			Size = UDim2.new(1, 0, 0, 40),
			LayoutOrder = 1,
			Parent = cuerpo,
		})
	end
	Kit.texto({
		Text = `{d.emoji} Dificultad: {d.nombre}`,
		TextColor3 = d.color,
		Size = UDim2.new(1, 0, 0, 36),
		LayoutOrder = 2,
		Parent = cuerpo,
	})
	for i = 1, sala.max do
		local m = sala.miembros[i]
		local fila = Kit.nuevo("Frame", {
			BackgroundColor3 = if m then C.Blanco else Color3.fromRGB(235, 228, 245),
			Size = UDim2.new(1, 0, 0, 58),
			LayoutOrder = 2 + i,
			Parent = cuerpo,
		})
		Kit.esquinas(fila, 16)
		Kit.borde(fila, 3, if m and m.listo then C.Verde else C.Gris)
		local texto = "➕ Hueco libre"
		if m then
			texto = (if m.anfitrion then "👑 " else "🙂 ") .. m.nombre .. "   " .. (if m.listo then "✅ ¡Listo!" else "⏳ Preparándose")
		end
		Kit.texto({
			Text = texto,
			TextColor3 = if m then C.Oscuro else C.Gris,
			ConBorde = false,
			Position = UDim2.fromOffset(16, 8),
			Size = UDim2.new(1, -32, 1, -16),
			TextXAlignment = Enum.TextXAlignment.Left,
			Parent = fila,
		})
		if m then
			Kit.pop(fila, 0.9)
		end
	end
	local botones = Kit.nuevo("Frame", { BackgroundTransparency = 1, Size = UDim2.new(1, 0, 0, 80), LayoutOrder = 20, Parent = cuerpo })
	Kit.lista(botones, 14, true, true)
	if sala.esAnfitrion then
		local empezar = Kit.boton("🚐 ¡EMPEZAR!", C.Verde, function()
			accion("empezar")
		end, { Size = UDim2.fromOffset(300, 76), Parent = botones })
		Kit.latido(empezar)
	else
		local yo = nil
		for _, m in sala.miembros do
			if m.userId == game:GetService("Players").LocalPlayer.UserId then
				yo = m
			end
		end
		Kit.boton(if yo and yo.listo then "❌ No estoy listo" else "✅ ¡Estoy listo!", if yo and yo.listo then C.Naranja else C.Verde, function()
			accion("listo")
		end, { Size = UDim2.fromOffset(300, 76), Parent = botones })
	end
	Kit.boton("💌 Invitar", C.Rosa, function()
		local ok, mensaje = Invitar.abrir()
		if not ok and mensaje then
			Efectos.aviso(mensaje, C.Naranja)
		end
	end, { Size = UDim2.fromOffset(170, 76), Parent = botones })
	Kit.boton("🚪 Salir", C.Rojo, function()
		accion("salir")
	end, { Size = UDim2.fromOffset(140, 76), Parent = botones })
end

function LobbyUI.marcarDificultad()
	local sala = Estado.lobby and Estado.lobby.mia
	if sala then
		elegida = sala.dificultad
	elseif Estado.datos and Estado.datos.dificultad and Dificultades.porId[Estado.datos.dificultad] then
		elegida = Estado.datos.dificultad
	end
	for id, t in tarjetasDificultad do
		local seleccionada = id == elegida
		t.BackgroundTransparency = if seleccionada then 0 else 0.5
		local borde = t:FindFirstChildOfClass("UIStroke")
		if borde then
			borde.Thickness = if seleccionada then 7 else 4
			borde.Color = if seleccionada then C.Amarillo else C.Oscuro
		end
	end
end

function LobbyUI.dibujar()
	gui.Enabled = Estado.partida == nil
	if not gui.Enabled then
		return
	end
	panelDificultad.Visible = not oculto
	panelSalas.Visible = not oculto
	titulo.Visible = not oculto
	botonOcultar.Text = if oculto then "📋 Menú" else "👀 Pasear"

	local lobby = Estado.lobby
	local sala = lobby and lobby.mia
	LobbyUI.marcarDificultad()

	for _, h in cuerpo:GetChildren() do
		h:Destroy()
	end
	if sala then
		dibujarSala(sala)
	else
		tituloSalas.Text = "2️⃣ ¡A jugar!"
		dibujarSinSala(lobby)
	end
end

function LobbyUI.iniciar()
	Estado.Cambio:Connect(function(clave)
		if clave == "partida" or clave == "lobby" then
			LobbyUI.dibujar()
		elseif clave == "datos" then
			-- Las monedas cambian a menudo: no reconstruimos todo (se perdería lo escrito en el código).
			LobbyUI.marcarDificultad()
		end
	end)
	LobbyUI.dibujar()
end

return LobbyUI
