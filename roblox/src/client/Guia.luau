-- Tutorial con flechas: resalta el siguiente sitio al que hay que ir y traza una línea hasta él.
-- Se enciende sola durante los primeros días y se puede activar/desactivar con el botón 🧭 del HUD.
local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local RunService = game:GetService("RunService")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Config = require(Shared.Config)
local Tema = require(Shared.Tema)
local Estado = require(script.Parent.Estado)

local Guia = {
	forzada = nil :: boolean?, -- nil = automática según los días jugados
}

local PARTES_TAREA = {
	ventanilla = "Persiana",
	toldo = "ParedDerAtras",
	mesas = "MesasPlegadas",
	fogones = "Fogon",
	cartel = "Cartel",
}

local resaltado = Instance.new("Highlight")
resaltado.FillColor = Tema.Colores.Amarillo
resaltado.OutlineColor = Tema.Colores.Blanco
resaltado.FillTransparency = 0.5
resaltado.DepthMode = Enum.HighlightDepthMode.AlwaysOnTop
resaltado.Enabled = false
resaltado.Parent = workspace

local flecha = Instance.new("BillboardGui")
flecha.Size = UDim2.fromOffset(90, 90)
flecha.AlwaysOnTop = true
flecha.LightInfluence = 0
flecha.Enabled = false
local textoFlecha = Instance.new("TextLabel")
textoFlecha.BackgroundTransparency = 1
textoFlecha.Size = UDim2.fromScale(1, 1)
textoFlecha.TextScaled = true
textoFlecha.Text = "⬇️"
textoFlecha.Parent = flecha
flecha.Parent = workspace

local destinoAdjunto = Instance.new("Attachment")
local origenAdjunto = Instance.new("Attachment")
local rayo = Instance.new("Beam")
rayo.Attachment0 = origenAdjunto
rayo.Attachment1 = destinoAdjunto
rayo.Width0 = 0.6
rayo.Width1 = 0.6
rayo.FaceCamera = true
rayo.LightEmission = 1
rayo.Transparency = NumberSequence.new(0.2)
rayo.Color = ColorSequence.new(Tema.Colores.Amarillo, Tema.Colores.Rosa)
rayo.Enabled = false
rayo.Parent = workspace.Terrain
destinoAdjunto.Parent = workspace.Terrain

function Guia.activa(): boolean
	if Guia.forzada ~= nil then
		return Guia.forzada
	end
	local datos = Estado.datos
	return datos == nil or (datos.diasCompletados or 0) < Config.DIAS_TUTORIAL
end

local function buscar(p, nombre: string): BasePart?
	local carpeta = workspace:FindFirstChild("Partida_" .. tostring(p.slot))
	local auto = carpeta and carpeta:FindFirstChild("Autocaravana")
	local parte = auto and auto:FindFirstChild(nombre, true)
	return if parte and parte:IsA("BasePart") then parte else nil
end

-- Decide a qué parte hay que ir ahora.
local function objetivo(): BasePart?
	local p = Estado.partida
	if not p or not p.slot then
		return nil
	end
	if p.fase == "viaje" then
		if not p.solo and p.conductor == nil then
			return buscar(p, "AsientoConductor")
		end
		return nil
	elseif p.fase == "montaje" then
		for _, t in p.tareas do
			if not t.hecha then
				return buscar(p, PARTES_TAREA[t.id] or "")
			end
		end
		return nil
	elseif p.fase ~= "servicio" then
		return nil
	end
	local mano = p.mano
	local pedidos = p.pedidos or {}
	table.sort(pedidos, function(a, b)
		return a.resto < b.resto
	end)
	if not mano then
		for _, e in p.olla or {} do
			if e.lista then
				return buscar(p, "Fogon")
			end
		end
		local urgente = pedidos[1]
		if urgente then
			return buscar(p, "Caja_" .. urgente.pasta)
		end
		return nil
	elseif mano.estado == "cruda" then
		return buscar(p, "Fogon")
	elseif mano.estado == "pasada" then
		return buscar(p, "Basura")
	elseif not mano.salsa then
		for _, pedido in pedidos do
			if pedido.pasta == mano.pasta then
				return buscar(p, "Salsa_" .. pedido.salsa)
			end
		end
		return buscar(p, "Salsa_tomate")
	elseif not mano.extra then
		-- ¿Alguien pidió este plato con un extra y nadie lo pidió sin él? Entonces toca el extra.
		local conExtra, sinExtra = nil, false
		for _, pedido in pedidos do
			if pedido.pasta == mano.pasta and pedido.salsa == mano.salsa then
				if pedido.extra then
					conExtra = conExtra or pedido.extra
				else
					sinExtra = true
				end
			end
		end
		if conExtra and not sinExtra then
			return buscar(p, "Extra_" .. conExtra)
		end
	end
	return buscar(p, "Mostrador")
end

function Guia.iniciar()
	RunService.RenderStepped:Connect(function()
		local destino = if Guia.activa() then objetivo() else nil
		local personaje = Players.LocalPlayer.Character
		local raiz = personaje and personaje:FindFirstChild("HumanoidRootPart") :: BasePart?
		local hay = destino ~= nil
		resaltado.Enabled = hay
		flecha.Enabled = hay
		rayo.Enabled = hay and raiz ~= nil
		if not destino then
			return
		end
		resaltado.Adornee = destino
		flecha.Adornee = destino
		flecha.StudsOffsetWorldSpace = Vector3.new(0, destino.Size.Y / 2 + 3 + math.abs(math.sin(os.clock() * 4)) * 1.5, 0)
		destinoAdjunto.WorldPosition = destino.Position
		if raiz then
			if origenAdjunto.Parent ~= raiz then
				origenAdjunto.Parent = raiz
			end
		end
		resaltado.FillTransparency = 0.35 + math.abs(math.sin(os.clock() * 3)) * 0.4
	end)
end

return Guia
