-- HUD de la partida: qué hay que hacer en cada fase, explicado con emojis y botones grandes.
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local RunService = game:GetService("RunService")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Tema = require(Shared.Tema)
local Remotos = require(Shared.Remotos)
local Recetas = require(Shared.Recetas)
local Pueblos = require(Shared.Pueblos)
local Formato = require(Shared.Formato)
local Temporadas = require(Shared.Temporadas)
local Kit = require(script.Parent.Kit)
local Efectos = require(script.Parent.Efectos)
local Estado = require(script.Parent.Parent.Estado)
local Conduccion = require(script.Parent.Parent.Conduccion)
local Guia = require(script.Parent.Parent.Guia)
local Sonidos = require(script.Parent.Parent.Sonidos)
local Invitar = require(script.Parent.Parent.Invitar)

local C = Tema.Colores
local HUD = {}

local gui, raiz = Kit.pantalla("HUD", 5)
gui.Enabled = false

local function accion(nombre: string, argumento: any?)
	local ok, mensaje = Remotos.funcion("AccionPartida"):InvokeServer(nombre, argumento)
	if mensaje then
		Efectos.aviso(mensaje, if ok then C.Verde else C.Rojo)
	end
end

-- ===== Cartel superior =====
local cartel = Kit.panel({
	AnchorPoint = Vector2.new(0.5, 0),
	Position = UDim2.new(0.5, 80, 0, 76),
	Size = UDim2.fromOffset(600, 112),
	Parent = raiz,
})
local tituloFase = Kit.texto({
	Text = "",
	TextColor3 = C.Rosa,
	Position = UDim2.fromOffset(16, 8),
	Size = UDim2.new(1, -32, 0, 48),
	Parent = cartel,
})
local subtitulo = Kit.texto({
	Text = "",
	TextColor3 = C.Oscuro,
	ConBorde = false,
	Position = UDim2.fromOffset(16, 60),
	Size = UDim2.new(1, -32, 0, 40),
	Parent = cartel,
})
-- Barra de progreso del viaje
local carril = Kit.nuevo("Frame", {
	BackgroundColor3 = Color3.fromRGB(90, 90, 120),
	Position = UDim2.fromOffset(24, 66),
	Size = UDim2.new(1, -48, 0, 30),
	Visible = false,
	Parent = cartel,
})
Kit.esquinas(carril, 15)
Kit.borde(carril, 3)
local relleno = Kit.nuevo("Frame", { BackgroundColor3 = C.Lima, Size = UDim2.fromScale(0, 1), Parent = carril })
Kit.esquinas(relleno, 15)
local iconoAuto = Kit.texto({
	Text = "🚐",
	ConBorde = false,
	AnchorPoint = Vector2.new(0.5, 0.5),
	Position = UDim2.fromScale(0, 0.5),
	Size = UDim2.fromOffset(46, 46),
	ZIndex = 3,
	Parent = carril,
})
local iconoMeta = Kit.texto({
	Text = "🏁",
	ConBorde = false,
	AnchorPoint = Vector2.new(1, 0.5),
	Position = UDim2.fromScale(1, 0.5),
	Size = UDim2.fromOffset(40, 40),
	ZIndex = 2,
	Parent = carril,
})

-- ===== Contadores a la izquierda =====
local columna = Kit.nuevo("Frame", {
	BackgroundTransparency = 1,
	Position = UDim2.fromOffset(18, 132),
	Size = UDim2.fromOffset(250, 300),
	Parent = raiz,
})
Kit.lista(columna, 8)
local function contador(color: Color3, orden: number): TextLabel
	local f = Kit.nuevo("Frame", { BackgroundColor3 = color, Size = UDim2.fromOffset(240, 50), LayoutOrder = orden, Parent = columna })
	Kit.esquinas(f, 25)
	Kit.borde(f, 4)
	Kit.degradado(f, Color3.new(1, 1, 1), Color3.fromRGB(215, 215, 215))
	Kit.margen(f, 8)
	return Kit.texto({ Size = UDim2.fromScale(1, 1), Parent = f })
end
local textoGanado = contador(C.Amarillo, 1)
local textoMasa = contador(C.Naranja, 2)
local textoCombo = contador(C.Rosa, 3)
local textoClientes = contador(C.Turquesa, 4)

Kit.boton("🚪 Lobby", C.Rojo, function()
	accion("salir")
end, { Position = UDim2.fromOffset(18, 66), Size = UDim2.fromOffset(150, 54), Parent = raiz })

-- Botón para encender o apagar la guía con flechas
local botonGuia = Kit.boton("🧭 Guía", C.Turquesa, nil, {
	Position = UDim2.fromOffset(180, 66),
	Size = UDim2.fromOffset(150, 54),
	Parent = raiz,
})
local function textoGuia()
	botonGuia.Text = if Guia.activa() then "🧭 Guía: SÍ" else "🧭 Guía: NO"
	botonGuia.BackgroundColor3 = if Guia.activa() then C.Turquesa else C.Gris
end
botonGuia.Activated:Connect(function()
	Guia.forzada = not Guia.activa()
	textoGuia()
end)

Kit.boton("💌 Invitar", C.Rosa, function()
	local ok, mensaje = Invitar.abrir()
	if not ok and mensaje then
		Efectos.aviso(mensaje, C.Naranja)
	end
end, { Position = UDim2.fromOffset(342, 12), Size = UDim2.fromOffset(150, 54), Parent = raiz })

-- Avisos de eventos
local cintaEvento = Kit.texto({
	Text = "",
	TextColor3 = C.Amarillo,
	AnchorPoint = Vector2.new(0.5, 0),
	Position = UDim2.new(0.5, 80, 0, 196),
	Size = UDim2.fromOffset(520, 52),
	GrosorBorde = 5,
	Visible = false,
	Parent = raiz,
})
Kit.latido(cintaEvento)

-- ===== Lista de tareas del montaje =====
local panelTareas = Kit.panel({
	AnchorPoint = Vector2.new(0, 0.5),
	Position = UDim2.new(0, 18, 0.62, 0),
	Size = UDim2.fromOffset(330, 330),
	Visible = false,
	Parent = raiz,
})
Kit.texto({
	Text = "🛠️ Preparad el puesto",
	TextColor3 = C.Naranja,
	Position = UDim2.fromOffset(12, 10),
	Size = UDim2.new(1, -24, 0, 40),
	Parent = panelTareas,
})
local listaTareas = Kit.nuevo("Frame", {
	BackgroundTransparency = 1,
	Position = UDim2.fromOffset(14, 58),
	Size = UDim2.new(1, -28, 1, -68),
	Parent = panelTareas,
})
Kit.lista(listaTareas, 6)

-- ===== Pista de qué hacer con lo que llevas en la mano =====
local pista = Kit.panel({
	AnchorPoint = Vector2.new(0.5, 1),
	Position = UDim2.new(0.5, 0, 1, -18),
	Size = UDim2.fromOffset(620, 74),
	BackgroundColor3 = C.Blanco,
	Visible = false,
	Parent = raiz,
})
local textoPista = Kit.texto({ Text = "", TextColor3 = C.Oscuro, ConBorde = false, Size = UDim2.fromScale(1, 1), Parent = pista })
Kit.margen(pista, 10)

-- ===== Viaje: amasar, conducir =====
local avisoConductor = Kit.texto({
	Text = "🚐 ¡Alguien tiene que conducir!\nPulsa «Conducir» o acércate al volante rojo",
	TextColor3 = C.Amarillo,
	AnchorPoint = Vector2.new(0.5, 0),
	Position = UDim2.new(0.5, 80, 0, 250),
	Size = UDim2.fromOffset(700, 90),
	GrosorBorde = 5,
	Visible = false,
	Parent = raiz,
})
Kit.latido(avisoConductor)

local botonAmasar = Kit.boton("🥖\nAMASAR", C.Naranja, nil, {
	AnchorPoint = Vector2.new(1, 1),
	Position = UDim2.new(1, -30, 1, -30),
	Size = UDim2.fromOffset(190, 190),
	Visible = false,
	Parent = raiz,
})
botonAmasar:FindFirstChildOfClass("UICorner").CornerRadius = UDim.new(1, 0)
botonAmasar.Activated:Connect(function()
	Remotos.evento("Amasar"):FireServer()
	Sonidos.tocar("amasar", true)
	Efectos.saltito(botonAmasar, "+🥖", C.Amarillo)
end)

local botonConducir = Kit.boton("🚐 ¡Conducir!", C.Rojo, function()
	accion("conducir")
end, {
	AnchorPoint = Vector2.new(0.5, 1),
	Position = UDim2.new(0.5, 0, 1, -30),
	Size = UDim2.fromOffset(300, 80),
	Visible = false,
	Parent = raiz,
})
Kit.latido(botonConducir)

local controles = Kit.nuevo("Frame", {
	BackgroundTransparency = 1,
	Size = UDim2.fromScale(1, 1),
	Visible = false,
	Parent = raiz,
})
local function botonMantener(texto: string, color: Color3, posicion: UDim2, alPulsar: (boolean) -> ())
	local b = Kit.boton(texto, color, nil, {
		AnchorPoint = Vector2.new(0.5, 1),
		Position = posicion,
		Size = UDim2.fromOffset(130, 130),
		Parent = controles,
	})
	b:FindFirstChildOfClass("UICorner").CornerRadius = UDim.new(1, 0)
	b.MouseButton1Down:Connect(function()
		alPulsar(true)
	end)
	b.MouseButton1Up:Connect(function()
		alPulsar(false)
	end)
	b.MouseLeave:Connect(function()
		alPulsar(false)
	end)
end
botonMantener("◀", C.Azul, UDim2.new(0, 100, 1, -30), function(si)
	Conduccion.tactilVolante = if si then -1 else 0
end)
botonMantener("▶", C.Azul, UDim2.new(0, 250, 1, -30), function(si)
	Conduccion.tactilVolante = if si then 1 else 0
end)
botonMantener("🚀", C.Lima, UDim2.new(1, -100, 1, -170), function(si)
	Conduccion.tactilAcelerador = if si then 1 else 0
end)
botonMantener("🛑", C.Rojo, UDim2.new(1, -100, 1, -30), function(si)
	Conduccion.tactilAcelerador = if si then -1 else 0
end)
Kit.boton("🪑 Dejar el volante", C.Morado, function()
	accion("dejarVolante")
end, {
	AnchorPoint = Vector2.new(0.5, 1),
	Position = UDim2.new(0.5, 0, 1, -30),
	Size = UDim2.fromOffset(280, 64),
	Parent = controles,
})
Kit.texto({
	Text = "◀ ▶ esquiva los conos  ·  🚀 acelera  ·  🪙 recoge monedas",
	AnchorPoint = Vector2.new(0.5, 1),
	Position = UDim2.new(0.5, 0, 1, -104),
	Size = UDim2.fromOffset(620, 34),
	Parent = controles,
})

-- ===== Resumen del día =====
local panelResumen = Kit.panel({
	AnchorPoint = Vector2.new(0.5, 0.5),
	Position = UDim2.fromScale(0.5, 0.56),
	Size = UDim2.fromOffset(760, 500),
	Visible = false,
	Parent = raiz,
})

local function dibujarResumen(p)
	Kit.limpiar(panelResumen)
	local r = p.resumen or { estrellas = 0, servidos = 0, enfadados = 0, mejorCombo = 0 }
	Kit.texto({
		Text = "🌙 ¡Fin del servicio!",
		TextColor3 = C.Morado,
		Position = UDim2.fromOffset(20, 14),
		Size = UDim2.new(1, -40, 0, 54),
		Parent = panelResumen,
	})
	local estrellas = string.rep("⭐", r.estrellas) .. string.rep("☆", 3 - r.estrellas)
	local textoEstrellas = Kit.texto({
		Text = estrellas,
		TextColor3 = C.Amarillo,
		Position = UDim2.fromOffset(20, 72),
		Size = UDim2.new(1, -40, 0, 64),
		Parent = panelResumen,
	})
	Kit.pop(textoEstrellas, 0.2)
	Kit.texto({
		Text = `😍 {r.servidos} servidos   😡 {r.enfadados} enfadados   🔥 combo x{r.mejorCombo}\n🪙 Ganaste {Formato.numero(p.ganado)} monedas`
			.. (if r.estrellas == 3 then "  (+20% por día perfecto)" else "")
			.. (if r.critico then "\n🧐 ¡El crítico quedó encantado! (+50%)" else "")
			.. (if p.selloNuevo then "\n🏅 ¡Nuevo sello de la Gran Gira!" else ""),
		TextColor3 = C.Oscuro,
		ConBorde = false,
		Position = UDim2.fromOffset(20, 142),
		Size = UDim2.new(1, -40, 0, 70),
		Parent = panelResumen,
	})
	if p.esAnfitrion then
		Kit.texto({
			Text = "🗺️ ¿A dónde vamos ahora?",
			TextColor3 = C.Azul,
			Position = UDim2.fromOffset(20, 222),
			Size = UDim2.new(1, -40, 0, 40),
			Parent = panelResumen,
		})
		local destinos = Kit.nuevo("ScrollingFrame", {
			BackgroundTransparency = 1,
			BorderSizePixel = 0,
			Position = UDim2.fromOffset(20, 270),
			Size = UDim2.new(1, -40, 0, 130),
			AutomaticCanvasSize = Enum.AutomaticSize.X,
			CanvasSize = UDim2.new(),
			ScrollingDirection = Enum.ScrollingDirection.X,
			ScrollBarThickness = 8,
			Parent = panelResumen,
		})
		Kit.lista(destinos, 10, true)
		for i, id in p.pueblos do
			local pueblo = Pueblos.porId[id]
			Kit.boton(`{pueblo.emoji}\n{pueblo.nombre}\n×{pueblo.multiplicador}`, pueblo.casas[1], function()
				accion("viajar", id)
			end, { Size = UDim2.fromOffset(200, 116), LayoutOrder = i, Parent = destinos })
		end
		Kit.boton("🏠 Volver todos al lobby", C.Rojo, function()
			accion("lobby")
		end, {
			AnchorPoint = Vector2.new(0.5, 1),
			Position = UDim2.new(0.5, 0, 1, -18),
			Size = UDim2.fromOffset(360, 62),
			Parent = panelResumen,
		})
	else
		Kit.texto({
			Text = `⏳ {p.anfitrion} está eligiendo el siguiente pueblo...`,
			TextColor3 = C.Azul,
			Position = UDim2.fromOffset(20, 250),
			Size = UDim2.new(1, -40, 0, 50),
			Parent = panelResumen,
		})
	end
	Kit.pop(panelResumen, 0.6)
end

-- ===== Actualización =====
local faseAnterior = nil

local function hayCritico(p): boolean
	for _, pedido in p.pedidos or {} do
		if pedido.critico then
			return true
		end
	end
	return false
end

local function textoMano(p): string
	local m = p.mano
	if not m then
		return "👉 Coge pasta de una caja 📦"
	end
	local pasta = Recetas.pastaPorId[m.pasta]
	if m.estado == "cruda" then
		return `{pasta.emoji} Llevas {pasta.nombre} cruda → 🍲 ¡a la olla!`
	elseif m.estado == "pasada" then
		return "💀 Pasta pasada → 🗑️ ¡a la basura!"
	elseif not m.salsa then
		return `{pasta.emoji} {pasta.nombre} cocida → 🍅 ¡échale salsa!`
	end
	local salsa = Recetas.salsaPorId[m.salsa]
	if m.extra then
		local extra = Recetas.extraPorId[m.extra]
		return `{pasta.emoji}{salsa.emoji}{extra.emoji} ¡Listo! → 🛎️ sírvelo en la ventanilla`
	end
	for _, pedido in p.pedidos or {} do
		if pedido.pasta == m.pasta and pedido.salsa == m.salsa and pedido.extra then
			local extra = Recetas.extraPorId[pedido.extra]
			return `{pasta.emoji}{salsa.emoji} → ¿le pones {extra.emoji} {extra.nombre}? ¡Paga más! (o sírvelo así)`
		end
	end
	return `{pasta.emoji}{salsa.emoji} ¡Listo! → 🛎️ sírvelo en la ventanilla`
end

function HUD.actualizar()
	local p = Estado.partida
	gui.Enabled = p ~= nil
	if not p then
		faseAnterior = nil
		return
	end
	local pueblo = Pueblos.porId[p.pueblo]
	local cambioFase = p.fase ~= faseAnterior
	faseAnterior = p.fase

	textoGanado.Text = "🪙 Hoy: " .. Formato.numero(p.ganado) .. (if (p.bonoAmigos or 1) > 1 then " 🤝" else "")
	textoMasa.Text = "🥖 Masa: " .. Formato.numero(p.masa)
	textoCombo.Text = "🔥 Combo x" .. p.combo
	textoClientes.Text = `😍 {p.servidos}   😡 {p.enfadados}`
	textoCombo.Parent.Visible = p.fase == "servicio"
	textoClientes.Parent.Visible = p.fase == "servicio"

	local enViaje = p.fase == "viaje"
	carril.Visible = enViaje
	subtitulo.Visible = not enViaje
	botonAmasar.Visible = enViaje and not p.eresConductor
	controles.Visible = enViaje and p.eresConductor
	avisoConductor.Visible = enViaje and not p.solo and p.conductor == nil
	botonConducir.Visible = enViaje and p.conductor == nil
	if p.horaPunta then
		cintaEvento.Text = "⚡ ¡HORA PUNTA! Todo paga ×2 ⚡"
		cintaEvento.Visible = true
	elseif enViaje and p.turbo then
		cintaEvento.Text = "⚡ ¡TURBO! ⚡"
		cintaEvento.Visible = true
	elseif p.fase == "servicio" and hayCritico(p) then
		cintaEvento.Text = "🧐 ¡El CRÍTICO está en la cola! 🧐"
		cintaEvento.Visible = true
	elseif enViaje and p.temporada then
		local temporada = Temporadas.porId[p.temporada]
		cintaEvento.Text = if temporada
			then `{temporada.emoji} {temporada.nombre} · +{math.floor((temporada.bono - 1) * 100 + 0.5)}% {temporada.emoji}`
			else ""
		cintaEvento.Visible = temporada ~= nil
	else
		cintaEvento.Visible = false
	end
	textoGuia()
	panelTareas.Visible = p.fase == "montaje"
	pista.Visible = p.fase == "servicio"
	panelResumen.Visible = p.fase == "resumen"

	if enViaje then
		tituloFase.Text = `🚐 Rumbo a {pueblo.nombre} {pueblo.emoji}`
		relleno.Size = UDim2.fromScale(p.progreso, 1)
		iconoAuto.Position = UDim2.fromScale(p.progreso, 0.5)
		iconoMeta.Text = pueblo.emoji
	elseif p.fase == "montaje" then
		tituloFase.Text = `🛠️ ¡Llegamos a {pueblo.nombre}!`
		local hechas = 0
		Kit.limpiar(listaTareas)
		for i, t in p.tareas do
			if t.hecha then
				hechas += 1
			end
			Kit.texto({
				Text = (if t.hecha then "✅ " else "⬜ ") .. t.emoji .. " " .. t.nombre,
				TextColor3 = if t.hecha then C.Verde else C.Oscuro,
				ConBorde = false,
				Size = UDim2.new(1, 0, 0, 42),
				TextXAlignment = Enum.TextXAlignment.Left,
				LayoutOrder = i,
				Parent = listaTareas,
			})
		end
		subtitulo.Text = `Busca los botones alrededor de la autocaravana  ({hechas}/{#p.tareas})`
	elseif p.fase == "servicio" then
		tituloFase.Text = `🍝 ¡Servicio en {pueblo.nombre}!`
		textoPista.Text = textoMano(p)
	elseif p.fase == "resumen" then
		tituloFase.Text = `🌙 Día terminado en {pueblo.nombre}`
		if cambioFase then
			dibujarResumen(p)
		end
	end
	if cambioFase then
		Kit.pop(cartel, 0.8)
	end
end

function HUD.iniciar()
	Estado.Cambio:Connect(function(clave)
		if clave == "partida" then
			HUD.actualizar()
		end
	end)
	-- Cuenta atrás calculada en el cliente con la hora del servidor
	RunService.RenderStepped:Connect(function()
		local p = Estado.partida
		if not p then
			return
		end
		local restante = p.fin - workspace:GetServerTimeNow()
		if p.fase == "servicio" then
			subtitulo.Text = "⏰ " .. Formato.tiempo(restante) .. "  ·  ¡Lee los pedidos y cocina!"
			subtitulo.TextColor3 = if restante < 15 then C.Rojo else C.Oscuro
		elseif p.fase == "resumen" then
			subtitulo.Text = `Seguimos solos en {Formato.tiempo(restante)}`
			subtitulo.TextColor3 = C.Oscuro
		end
	end)
	HUD.actualizar()
end

return HUD
