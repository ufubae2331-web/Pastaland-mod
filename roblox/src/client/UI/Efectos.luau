-- Avisos en pantalla, números flotantes, confeti y temblor de cámara.
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local TweenService = game:GetService("TweenService")
local RunService = game:GetService("RunService")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Tema = require(Shared.Tema)
local Remotos = require(Shared.Remotos)
local Mascotas = require(Shared.Mascotas)
local Kit = require(script.Parent.Kit)
local Sonidos = require(script.Parent.Parent.Sonidos)
local Ajustes = require(script.Parent.Parent.Ajustes)

local C = Tema.Colores
local Efectos = {}

local _, raiz = Kit.pantalla("Efectos", 50)
local columnaAvisos = Kit.nuevo("Frame", {
	BackgroundTransparency = 1,
	AnchorPoint = Vector2.new(0.5, 0),
	Position = UDim2.new(0.5, 0, 0, 150),
	Size = UDim2.fromOffset(700, 300),
	Parent = raiz,
})
Kit.lista(columnaAvisos, 8, false, true)

function Efectos.aviso(texto: string, color: Color3?)
	local caja = Kit.nuevo("Frame", {
		BackgroundColor3 = color or C.Morado,
		Size = UDim2.fromOffset(600, 54),
		Parent = columnaAvisos,
	})
	Kit.esquinas(caja, 27)
	Kit.borde(caja, 4)
	Kit.degradado(caja, Color3.new(1, 1, 1), Color3.fromRGB(210, 210, 210))
	Kit.texto({ Text = texto, Size = UDim2.fromScale(1, 1), Parent = caja }).TextWrapped = true
	Kit.margen(caja, 8)
	Kit.pop(caja)
	-- Como mucho 4 avisos a la vez
	local avisos = {}
	for _, h in columnaAvisos:GetChildren() do
		if h:IsA("Frame") then
			table.insert(avisos, h)
		end
	end
	if #avisos > 4 then
		avisos[1]:Destroy()
	end
	task.delay(3, function()
		if caja.Parent then
			TweenService:Create(caja, TweenInfo.new(0.3), { BackgroundTransparency = 1 }):Play()
			task.wait(0.3)
			caja:Destroy()
		end
	end)
end

function Efectos.flotante(posicion: Vector3, texto: string, color: Color3?)
	local ancla = Instance.new("Part")
	ancla.Anchored = true
	ancla.CanCollide = false
	ancla.CanQuery = false
	ancla.Transparency = 1
	ancla.Size = Vector3.one
	ancla.Position = posicion
	ancla.Parent = workspace
	local cartel = Kit.nuevo("BillboardGui", {
		Size = UDim2.fromOffset(240, 60),
		AlwaysOnTop = true,
		LightInfluence = 0,
		Parent = ancla,
	})
	local etiqueta = Kit.texto({
		Text = texto,
		TextColor3 = color or C.Amarillo,
		Size = UDim2.fromScale(1, 1),
		GrosorBorde = 4,
		Parent = cartel,
	})
	Kit.pop(etiqueta, 0.3)
	TweenService:Create(ancla, TweenInfo.new(1.3, Enum.EasingStyle.Quad, Enum.EasingDirection.Out), {
		Position = posicion + Vector3.new(0, 6, 0),
	}):Play()
	task.delay(0.9, function()
		TweenService:Create(etiqueta, TweenInfo.new(0.4), { TextTransparency = 1 }):Play()
	end)
	task.delay(1.3, function()
		ancla:Destroy()
	end)
end

-- Texto que sale de un punto de la pantalla (por ejemplo al pulsar un botón).
function Efectos.saltito(desde: GuiObject, texto: string, color: Color3?)
	local pos = desde.AbsolutePosition + desde.AbsoluteSize / 2
	local escala = raiz:FindFirstChildOfClass("UIScale")
	local s = if escala then escala.Scale else 1
	local etiqueta = Kit.texto({
		Text = texto,
		TextColor3 = color or C.Amarillo,
		AnchorPoint = Vector2.new(0.5, 0.5),
		Position = UDim2.fromOffset(pos.X / s + math.random(-50, 50), pos.Y / s - 40),
		Size = UDim2.fromOffset(120, 40),
		Parent = raiz,
	})
	TweenService:Create(etiqueta, TweenInfo.new(0.7, Enum.EasingStyle.Quad, Enum.EasingDirection.Out), {
		Position = etiqueta.Position - UDim2.fromOffset(0, 90),
		TextTransparency = 1,
	}):Play()
	task.delay(0.7, function()
		etiqueta:Destroy()
	end)
end

function Efectos.confeti()
	local ancho = raiz.AbsoluteSize.X
	local escala = raiz:FindFirstChildOfClass("UIScale")
	local s = if escala then escala.Scale else 1
	for _ = 1, if Ajustes.valores.graficosBajos then 20 else 70 do
		local trozo = Kit.nuevo("Frame", {
			BackgroundColor3 = Tema.colorAleatorio(),
			BorderSizePixel = 0,
			Size = UDim2.fromOffset(math.random(10, 18), math.random(14, 24)),
			Position = UDim2.fromOffset(math.random(0, math.floor(ancho / s)), -30),
			Rotation = math.random(0, 360),
			Parent = raiz,
		})
		local duracion = math.random(18, 32) / 10
		TweenService:Create(trozo, TweenInfo.new(duracion, Enum.EasingStyle.Quad, Enum.EasingDirection.In), {
			Position = trozo.Position + UDim2.new(0, math.random(-150, 150), 1, 60),
			Rotation = trozo.Rotation + math.random(-540, 540),
		}):Play()
		task.delay(duracion, function()
			trozo:Destroy()
		end)
	end
end

function Efectos.temblor()
	if not Ajustes.valores.temblor then
		return
	end
	local camara = workspace.CurrentCamera
	local fin = os.clock() + 0.35
	local conexion
	conexion = RunService.RenderStepped:Connect(function()
		if os.clock() > fin then
			conexion:Disconnect()
			return
		end
		camara.CFrame *= CFrame.new(math.random(-10, 10) / 40, math.random(-10, 10) / 40, 0)
	end)
end

-- Animación de abrir un huevo: tiembla, se rompe y sale la mascota.
function Efectos.huevo(id: string)
	local mascota = Mascotas.porId[id]
	if not mascota then
		return
	end
	local rareza = Mascotas.rarezas[mascota.rareza]
	local fondo = Kit.nuevo("Frame", {
		BackgroundColor3 = Color3.new(0, 0, 0),
		BackgroundTransparency = 0.45,
		Size = UDim2.fromScale(1, 1),
		ZIndex = 20,
		Parent = raiz,
	})
	local icono = Kit.texto({
		Text = "🥚",
		ConBorde = false,
		AnchorPoint = Vector2.new(0.5, 0.5),
		Position = UDim2.fromScale(0.5, 0.45),
		Size = UDim2.fromOffset(260, 260),
		ZIndex = 21,
		Parent = fondo,
	})
	Kit.pop(icono, 0.2)
	for i = 1, 8 do
		icono.Rotation = if i % 2 == 0 then 14 else -14
		Sonidos.tocar("clic", true)
		task.wait(0.12 + i * 0.015)
	end
	icono.Rotation = 0
	icono.Text = mascota.emoji
	Kit.pop(icono, 0.3)
	Sonidos.tocar("logro")
	Efectos.confeti()
	local nombre = Kit.texto({
		Text = `{mascota.nombre}\n{rareza.nombre} · +{math.floor(mascota.bono * 100)}% monedas`,
		TextColor3 = rareza.color,
		AnchorPoint = Vector2.new(0.5, 0),
		Position = UDim2.fromScale(0.5, 0.65),
		Size = UDim2.fromOffset(640, 110),
		GrosorBorde = 5,
		ZIndex = 21,
		Parent = fondo,
	})
	Kit.pop(nombre, 0.4)
	task.delay(2.6, function()
		fondo:Destroy()
	end)
end

function Efectos.iniciar()
	Remotos.evento("Efecto").OnClientEvent:Connect(function(datos)
		if type(datos) ~= "table" then
			return
		end
		if datos.tipo == "aviso" then
			Efectos.aviso(datos.texto, datos.color)
		elseif datos.tipo == "flotante" then
			Efectos.flotante(datos.posicion, datos.texto, datos.color)
			if string.find(datos.texto, "🪙", 1, true) then
				Sonidos.tocar("moneda", true)
			end
		elseif datos.tipo == "confeti" then
			Efectos.confeti()
		elseif datos.tipo == "temblor" then
			Efectos.temblor()
			Sonidos.tocar("choque", true)
		elseif datos.tipo == "logro" then
			Efectos.aviso(datos.texto, datos.color)
			Efectos.confeti()
			Sonidos.tocar("logro")
		elseif datos.tipo == "huevo" then
			task.spawn(Efectos.huevo, datos.mascota)
		elseif datos.tipo == "sonido" then
			Sonidos.tocar(datos.nombre)
		end
	end)
end

return Efectos
