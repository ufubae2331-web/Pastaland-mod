-- Recompensa diaria (ventana al entrar) y regalos por tiempo jugado (botón en la barra).
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local RunService = game:GetService("RunService")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Tema = require(Shared.Tema)
local Remotos = require(Shared.Remotos)
local Recompensas = require(Shared.Recompensas)
local Formato = require(Shared.Formato)
local Misiones = require(Shared.Misiones)
local Recetas = require(Shared.Recetas)
local Kit = require(script.Parent.Kit)
local Efectos = require(script.Parent.Efectos)
local Estado = require(script.Parent.Parent.Estado)
local Sonidos = require(script.Parent.Parent.Sonidos)
local PanelAjustes = require(script.Parent.PanelAjustes)

local C = Tema.Colores
local UIRecompensas = {}

local _, raiz = Kit.pantalla("Recompensas", 30)
local yaMostrada = false
local desfase = 0 -- diferencia entre el reloj del servidor (os.time) y el local

local function reclamar(tipo: string, indice: number?)
	local ok, mensaje = Remotos.funcion("Reclamar"):InvokeServer(tipo, indice)
	Efectos.aviso(mensaje, if ok then C.Verde else C.Rojo)
	if ok then
		Efectos.confeti()
		Sonidos.tocar("logro")
	end
	return ok
end

-- ===== Ventana de recompensa diaria =====
local ventana = Kit.panel({
	AnchorPoint = Vector2.new(0.5, 0.5),
	Position = UDim2.fromScale(0.5, 0.5),
	Size = UDim2.fromOffset(820, 420),
	Visible = false,
	ZIndex = 10,
	Parent = raiz,
})

local function dibujarVentana()
	Kit.limpiar(ventana)
	local datos = Estado.datos
	if not datos then
		return
	end
	local hoy = Recompensas.dia(os.time() + desfase)
	local racha = if datos.diario.ultimoDia == hoy - 1 then datos.diario.racha else 0
	local siguiente = (racha % #Recompensas.DIARIO) + 1
	Kit.texto({
		Text = "🎁 ¡Regalo diario!",
		TextColor3 = C.Rosa,
		Position = UDim2.fromOffset(20, 14),
		Size = UDim2.new(1, -40, 0, 56),
		Parent = ventana,
	})
	Kit.texto({
		Text = "Vuelve cada día: ¡el regalo crece con tu racha!",
		TextColor3 = C.Oscuro,
		ConBorde = false,
		Position = UDim2.fromOffset(20, 72),
		Size = UDim2.new(1, -40, 0, 30),
		Parent = ventana,
	})
	local fila = Kit.nuevo("Frame", {
		BackgroundTransparency = 1,
		Position = UDim2.fromOffset(20, 120),
		Size = UDim2.new(1, -40, 0, 160),
		Parent = ventana,
	})
	Kit.lista(fila, 10, true, true)
	for i, base in Recompensas.DIARIO do
		local hecho = i < siguiente
		local esHoy = i == siguiente
		local caja = Kit.nuevo("Frame", {
			BackgroundColor3 = if esHoy then C.Amarillo elseif hecho then C.Verde else C.Blanco,
			Size = UDim2.fromOffset(98, if esHoy then 150 else 130),
			LayoutOrder = i,
			Parent = fila,
		})
		Kit.esquinas(caja, 16)
		Kit.borde(caja, if esHoy then 6 else 3)
		Kit.texto({
			Text = `Día {i}\n{if i == 7 then "💎" elseif hecho then "✅" else "🎁"}\n🪙{Formato.numero(base)}`,
			TextColor3 = if hecho or esHoy then C.Blanco else C.Oscuro,
			Size = UDim2.fromScale(1, 1),
			Parent = caja,
		})
		Kit.margen(caja, 6)
		if esHoy then
			Kit.latido(caja)
		end
	end
	Kit.boton("¡Reclamar!", C.Verde, function()
		if reclamar("diario") then
			ventana.Visible = false
		end
	end, {
		AnchorPoint = Vector2.new(0.5, 1),
		Position = UDim2.new(0.5, -110, 1, -20),
		Size = UDim2.fromOffset(260, 72),
		Parent = ventana,
	})
	Kit.boton("Luego", C.Gris, function()
		ventana.Visible = false
	end, {
		AnchorPoint = Vector2.new(0.5, 1),
		Position = UDim2.new(0.5, 150, 1, -20),
		Size = UDim2.fromOffset(160, 72),
		Parent = ventana,
	})
end

-- ===== Ventana de misiones diarias =====
local panelMisiones = Kit.panel({
	AnchorPoint = Vector2.new(0.5, 0.5),
	Position = UDim2.fromScale(0.5, 0.52),
	Size = UDim2.fromOffset(760, 470),
	Visible = false,
	ZIndex = 10,
	Parent = raiz,
})

local function premioMision(id: string): number
	local datos = Estado.datos
	local mult = 1
	if datos then
		for _, p in require(Shared.Pueblos).lista do
			if datos.pueblos[p.id] then
				mult = math.max(mult, p.multiplicador)
			end
		end
	end
	return math.floor(Misiones.porId[id].premio * mult)
end

local function dibujarMisiones()
	Kit.limpiar(panelMisiones)
	local datos = Estado.datos
	Kit.texto({
		Text = "📋 Misiones de hoy",
		TextColor3 = C.Verde,
		Position = UDim2.fromOffset(20, 14),
		Size = UDim2.new(1, -100, 0, 54),
		TextXAlignment = Enum.TextXAlignment.Left,
		Parent = panelMisiones,
	})
	Kit.boton("✖", C.Rojo, function()
		panelMisiones.Visible = false
	end, { AnchorPoint = Vector2.new(1, 0), Position = UDim2.new(1, -16, 0, 14), Size = UDim2.fromOffset(54, 54), Parent = panelMisiones })
	if not datos or not datos.misiones then
		return
	end
	for i, m in datos.misiones.lista do
		local definicion = Misiones.porId[m.id]
		if not definicion then
			continue
		end
		local salsa = m.salsa and Recetas.salsaPorId[m.salsa]
		local terminada = m.progreso >= m.meta
		local tarjeta = Kit.nuevo("Frame", {
			BackgroundColor3 = C.Blanco,
			Position = UDim2.fromOffset(20, 80 + (i - 1) * 124),
			Size = UDim2.new(1, -40, 0, 112),
			Parent = panelMisiones,
		})
		Kit.esquinas(tarjeta, 18)
		Kit.borde(tarjeta, 4, if m.reclamada then C.Gris elseif terminada then C.Verde else C.Naranja)
		Kit.texto({
			Text = Misiones.texto(definicion, m.meta, if salsa then salsa.emoji .. " " .. salsa.nombre else nil),
			TextColor3 = C.Oscuro,
			ConBorde = false,
			Position = UDim2.fromOffset(16, 10),
			Size = UDim2.new(1, -250, 0, 44),
			TextXAlignment = Enum.TextXAlignment.Left,
			Parent = tarjeta,
		})
		local carril = Kit.nuevo("Frame", {
			BackgroundColor3 = Color3.fromRGB(225, 220, 235),
			Position = UDim2.fromOffset(16, 62),
			Size = UDim2.new(1, -250, 0, 32),
			Parent = tarjeta,
		})
		Kit.esquinas(carril, 16)
		local relleno = Kit.nuevo("Frame", {
			BackgroundColor3 = if terminada then C.Verde else C.Naranja,
			Size = UDim2.fromScale(math.clamp(m.progreso / m.meta, 0, 1), 1),
			Parent = carril,
		})
		Kit.esquinas(relleno, 16)
		Kit.texto({ Text = `{m.progreso} / {m.meta}`, Size = UDim2.fromScale(1, 1), ZIndex = 2, Parent = carril })
		local texto, color, activo
		if m.reclamada then
			texto, color, activo = "✅ Hecha", C.Gris, false
		elseif terminada then
			texto, color, activo = "🎁 🪙 " .. Formato.numero(premioMision(m.id)), C.Verde, true
		else
			texto, color, activo = "🪙 " .. Formato.numero(premioMision(m.id)), C.Gris, false
		end
		Kit.boton(texto, color, if activo
			then function()
				if reclamar("mision", i) then
					task.defer(dibujarMisiones)
				end
			end
			else nil, {
			AnchorPoint = Vector2.new(1, 0.5),
			Position = UDim2.new(1, -16, 0.5, 0),
			Size = UDim2.fromOffset(210, 70),
			Parent = tarjeta,
		})
	end
end

-- ===== Fila de botones: ajustes, misiones, diario y regalos =====
local fila = Kit.nuevo("Frame", {
	BackgroundTransparency = 1,
	AnchorPoint = Vector2.new(1, 0),
	Position = UDim2.new(1, -16, 0, 80),
	Size = UDim2.fromOffset(700, 56),
	Parent = raiz,
})
local disposicionFila = Kit.lista(fila, 10, true)
disposicionFila.HorizontalAlignment = Enum.HorizontalAlignment.Right
Kit.boton("⚙️", C.Azul, function()
	PanelAjustes.abrir()
end, { Size = UDim2.fromOffset(56, 56), LayoutOrder = 1, Parent = fila })
local botonMisiones = Kit.boton("📋 Misiones", C.Verde, function()
	panelMisiones.Visible = not panelMisiones.Visible
	if panelMisiones.Visible then
		dibujarMisiones()
		Kit.pop(panelMisiones, 0.6)
	end
end, { Size = UDim2.fromOffset(170, 56), LayoutOrder = 2, Parent = fila })

-- ===== Botón de regalos por tiempo =====
local botonRegalo = Kit.boton("🎁", C.Lima, nil, {
	Size = UDim2.fromOffset(250, 56),
	LayoutOrder = 4,
	Parent = fila,
})
local botonDiario = Kit.boton("📅 Diario", C.Naranja, function()
	dibujarVentana()
	ventana.Visible = true
	Kit.pop(ventana, 0.6)
end, {
	Size = UDim2.fromOffset(150, 56),
	LayoutOrder = 3,
	Parent = fila,
})

local function siguienteRegalo(): (number?, number)
	local datos = Estado.datos
	if not datos or not datos.sesion then
		return nil, 0
	end
	local jugado = (os.time() + desfase) - datos.sesion.inicio
	for i, r in Recompensas.REGALOS do
		if not datos.sesion.regalos[tostring(i)] then
			return i, r.minutos * 60 - jugado
		end
	end
	return nil, 0
end

botonRegalo.Activated:Connect(function()
	local indice, falta = siguienteRegalo()
	if indice and falta <= 0 then
		reclamar("regalo", indice)
	elseif indice then
		Efectos.aviso(`🎁 Tu regalo estará listo en {Formato.tiempo(falta)}`, C.Morado)
	end
end)

function UIRecompensas.iniciar()
	Estado.Cambio:Connect(function(clave)
		if clave == "partida" then
			-- Durante la partida la fila se esconde para dejar sitio al HUD (los paneles siguen accesibles en el lobby).
			fila.Visible = Estado.partida == nil
			if not fila.Visible then
				panelMisiones.Visible = false
				ventana.Visible = false
			end
			return
		end
		if clave ~= "datos" then
			return
		end
		if panelMisiones.Visible then
			dibujarMisiones()
		end
		-- Aviso visual si hay alguna misión lista para reclamar
		local lista = false
		for _, m in (Estado.datos.misiones and Estado.datos.misiones.lista) or {} do
			if m.progreso >= m.meta and not m.reclamada then
				lista = true
			end
		end
		botonMisiones.Text = if lista then "📋 ¡Premio!" else "📋 Misiones"
		local datos = Estado.datos
		if datos.ahora then
			desfase = datos.ahora - os.time()
		end
		-- Ventana automática una vez por sesión si hay regalo pendiente
		local hoy = Recompensas.dia(os.time() + desfase)
		if not yaMostrada and datos.diario.ultimoDia ~= hoy then
			yaMostrada = true
			task.delay(2, function()
				dibujarVentana()
				ventana.Visible = true
				Kit.pop(ventana, 0.6)
			end)
		end
		local pendiente = datos.diario.ultimoDia ~= hoy
		botonDiario.BackgroundColor3 = if pendiente then C.Naranja else C.Gris
	end)
	local ultimo = 0
	RunService.Heartbeat:Connect(function()
		if os.clock() - ultimo < 0.5 then
			return
		end
		ultimo = os.clock()
		local indice, falta = siguienteRegalo()
		if not indice then
			botonRegalo.Text = "🎁 ¡Todo abierto!"
			botonRegalo.BackgroundColor3 = C.Gris
		elseif falta <= 0 then
			botonRegalo.Text = "🎁 ¡ABRIR REGALO!"
			botonRegalo.BackgroundColor3 = C.Lima
		else
			botonRegalo.Text = "🎁 " .. Formato.tiempo(falta)
			botonRegalo.BackgroundColor3 = C.Morado
		end
	end)
end

return UIRecompensas
