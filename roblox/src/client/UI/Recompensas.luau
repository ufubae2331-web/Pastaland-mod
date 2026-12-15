-- Recompensa diaria (ventana al entrar) y regalos por tiempo jugado (botón en la barra).
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local RunService = game:GetService("RunService")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Tema = require(Shared.Tema)
local Remotos = require(Shared.Remotos)
local Recompensas = require(Shared.Recompensas)
local Formato = require(Shared.Formato)
local Kit = require(script.Parent.Kit)
local Efectos = require(script.Parent.Efectos)
local Estado = require(script.Parent.Parent.Estado)
local Sonidos = require(script.Parent.Parent.Sonidos)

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

-- ===== Botón de regalos por tiempo =====
local botonRegalo = Kit.boton("🎁", C.Lima, nil, {
	AnchorPoint = Vector2.new(1, 0),
	Position = UDim2.new(1, -16, 0, 80),
	Size = UDim2.fromOffset(250, 56),
	Parent = raiz,
})
local botonDiario = Kit.boton("📅 Diario", C.Naranja, function()
	dibujarVentana()
	ventana.Visible = true
	Kit.pop(ventana, 0.6)
end, {
	AnchorPoint = Vector2.new(1, 0),
	Position = UDim2.new(1, -276, 0, 80),
	Size = UDim2.fromOffset(150, 56),
	Parent = raiz,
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
		if clave ~= "datos" then
			return
		end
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
