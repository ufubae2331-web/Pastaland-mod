-- Clientes del puesto: muñequitos de colores con su pedido encima de la cabeza.
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local TweenService = game:GetService("TweenService")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Tema = require(Shared.Tema)
local Recetas = require(Shared.Recetas)
local Temporadas = require(Shared.Temporadas)
local Piezas = require(script.Parent.Mundo.Piezas)

export type Cliente = {
	modelo: Model,
	raiz: Part,
	cara: TextLabel,
	barra: Frame,
	pasta: string,
	salsa: string,
	extra: string?,
	puesto: number,
	paciencia: number,
	restante: number,
	estado: string, -- "llegando" | "esperando" | "yendose"
	vip: boolean,
	critico: boolean,
}

local CARAS = { "😀", "😊", "😋", "🤩", "😄", "🙂" }
local SOMBREROS = { "🎩", "👒", "🧢", "👑", "🎀", "" }

local Clientes = {}

function Clientes.crear(
	padre: Instance,
	inicio: CFrame,
	pastaId: string,
	salsaId: string,
	puesto: number,
	paciencia: number,
	especial: string?, -- "vip" | "critico" | nil
	extraId: string?
): Cliente
	local vip = especial == "vip"
	local critico = especial == "critico"
	local modelo = Instance.new("Model")
	modelo.Name = "Cliente"
	local color = if vip
		then Color3.fromRGB(255, 200, 40)
		elseif critico then Color3.fromRGB(70, 40, 110)
		else Tema.colorAleatorio()
	local raiz = Piezas.parte(modelo, {
		Name = "Cuerpo",
		Size = Vector3.new(2.6, 3.2, 1.8),
		CFrame = inicio * CFrame.new(0, 2.6, 0),
		Color = color,
		CanCollide = false,
		Material = if vip then Enum.Material.Neon else Enum.Material.SmoothPlastic,
	})
	local function pegada(props): Part
		local p = Piezas.parte(modelo, props)
		p.Anchored = false
		p.CanCollide = false
		p.Massless = true
		local soldadura = Instance.new("WeldConstraint")
		soldadura.Part0 = raiz
		soldadura.Part1 = p
		soldadura.Parent = p
		return p
	end
	local cabeza = pegada({
		Name = "Cabeza",
		Shape = Enum.PartType.Ball,
		Size = Vector3.new(2.6, 2.6, 2.6),
		CFrame = raiz.CFrame * CFrame.new(0, 2.8, 0),
		Color = Color3.fromRGB(255, 214, 170):Lerp(Color3.fromRGB(150, 100, 70), math.random()),
	})
	for _, x in { -0.7, 0.7 } do
		pegada({
			Name = "Pierna",
			Size = Vector3.new(0.9, 1.4, 0.9),
			CFrame = raiz.CFrame * CFrame.new(x, -2.2, 0),
			Color = Tema.Colores.Oscuro,
		})
	end

	-- Cara con emoji
	local guiCara = Instance.new("BillboardGui")
	guiCara.Size = UDim2.fromScale(2.6, 2.6)
	guiCara.LightInfluence = 0
	guiCara.Parent = cabeza
	local cara = Instance.new("TextLabel")
	cara.BackgroundTransparency = 1
	cara.Size = UDim2.fromScale(1, 1)
	cara.TextScaled = true
	cara.Text = if critico then "🧐" else CARAS[math.random(1, #CARAS)]
	cara.Parent = guiCara
	local temporada = Temporadas.activa(os.time())
	local sombreros = if temporada then temporada.sombreros else SOMBREROS
	local sombrero = if vip then "👑" elseif critico then "🎩" else sombreros[math.random(1, #sombreros)]
	if sombrero ~= "" then
		Piezas.flotante(cabeza, sombrero, 2, 2, 1.8)
	end

	-- Burbuja de pedido
	local pasta = Recetas.pastaPorId[pastaId]
	local salsa = Recetas.salsaPorId[salsaId]
	local extra = if extraId then Recetas.extraPorId[extraId] else nil
	local burbuja = Instance.new("BillboardGui")
	burbuja.Size = UDim2.fromOffset(150, 92)
	burbuja.StudsOffsetWorldSpace = Vector3.new(0, 4.6, 0)
	burbuja.MaxDistance = 90
	burbuja.LightInfluence = 0
	burbuja.Parent = cabeza
	local fondo = Instance.new("Frame")
	fondo.Size = UDim2.fromScale(1, 1)
	fondo.BackgroundColor3 = Tema.Colores.Blanco
	fondo.Parent = burbuja
	local esquinas = Instance.new("UICorner")
	esquinas.CornerRadius = UDim.new(0, 18)
	esquinas.Parent = fondo
	local borde = Instance.new("UIStroke")
	borde.Thickness = 4
	borde.Color = if vip then Color3.fromRGB(255, 190, 0) elseif critico then Tema.Colores.Morado else salsa.color
	borde.Thickness = if vip or critico then 7 else 4
	borde.Parent = fondo
	if vip or critico then
		fondo.BackgroundColor3 = if vip then Color3.fromRGB(255, 245, 200) else Color3.fromRGB(235, 220, 255)
		local etiqueta = Instance.new("TextLabel")
		etiqueta.BackgroundTransparency = 1
		etiqueta.AnchorPoint = Vector2.new(0.5, 1)
		etiqueta.Position = UDim2.fromScale(0.5, 0)
		etiqueta.Size = UDim2.new(1, 0, 0.35, 0)
		etiqueta.TextScaled = true
		etiqueta.Font = Tema.Fuente
		etiqueta.TextColor3 = if vip then Color3.fromRGB(255, 190, 0) else Tema.Colores.Morado
		etiqueta.Text = if vip then "👑 VIP ×5" else "🧐 CRÍTICO"
		etiqueta.Parent = fondo
		local b = Instance.new("UIStroke")
		b.Thickness = 3
		b.Color = Tema.Colores.Oscuro
		b.Parent = etiqueta
	end
	local iconos = Instance.new("TextLabel")
	iconos.BackgroundTransparency = 1
	iconos.Size = UDim2.new(1, 0, 0.5, 0)
	iconos.TextScaled = true
	iconos.Font = Tema.Fuente
	iconos.Text = pasta.emoji .. " + " .. salsa.emoji .. (if extra then " + " .. extra.emoji else "")
	iconos.Parent = fondo
	local nombre = Instance.new("TextLabel")
	nombre.BackgroundTransparency = 1
	nombre.Position = UDim2.fromScale(0.05, 0.5)
	nombre.Size = UDim2.new(0.9, 0, 0.28, 0)
	nombre.TextScaled = true
	nombre.Font = Tema.Fuente
	nombre.TextColor3 = Tema.Colores.Oscuro
	nombre.Text = pasta.nombre .. " con " .. salsa.nombre .. (if extra then " y " .. extra.nombre else "")
	nombre.Parent = fondo
	local carril = Instance.new("Frame")
	carril.Position = UDim2.fromScale(0.08, 0.8)
	carril.Size = UDim2.fromScale(0.84, 0.12)
	carril.BackgroundColor3 = Color3.fromRGB(220, 220, 220)
	carril.Parent = fondo
	Instance.new("UICorner", carril).CornerRadius = UDim.new(1, 0)
	local barra = Instance.new("Frame")
	barra.Size = UDim2.fromScale(1, 1)
	barra.BackgroundColor3 = Tema.Colores.Verde
	barra.Parent = carril
	Instance.new("UICorner", barra).CornerRadius = UDim.new(1, 0)

	modelo.PrimaryPart = raiz
	modelo.Parent = padre

	return {
		modelo = modelo,
		raiz = raiz,
		cara = cara,
		barra = barra,
		pasta = pastaId,
		salsa = salsaId,
		puesto = puesto,
		paciencia = paciencia,
		restante = paciencia,
		estado = "llegando",
		vip = vip,
		critico = critico,
		extra = extraId,
	}
end

-- Camina hasta un punto (CFrame en el suelo). Devuelve el Tween para esperar a que termine.
function Clientes.caminar(cliente: Cliente, destino: CFrame, velocidad: number?): Tween
	local final = destino * CFrame.new(0, 2.6, 0)
	local distancia = (final.Position - cliente.raiz.Position).Magnitude
	local mirando = CFrame.lookAt(cliente.raiz.Position, Vector3.new(final.X, cliente.raiz.Position.Y, final.Z))
	if distancia > 0.5 then
		cliente.raiz.CFrame = mirando
	end
	local tween = TweenService:Create(
		cliente.raiz,
		TweenInfo.new(distancia / (velocidad or 14), Enum.EasingStyle.Linear),
		{ CFrame = final }
	)
	tween:Play()
	return tween
end

function Clientes.actualizarBarra(cliente: Cliente)
	local f = math.clamp(cliente.restante / cliente.paciencia, 0, 1)
	cliente.barra.Size = UDim2.fromScale(f, 1)
	cliente.barra.BackgroundColor3 = if f > 0.5
		then Tema.Colores.Verde
		elseif f > 0.25 then Tema.Colores.Amarillo
		else Tema.Colores.Rojo
	if f < 0.25 then
		cliente.cara.Text = "😠"
	elseif f < 0.5 then
		cliente.cara.Text = "😐"
	end
end

function Clientes.reaccionar(cliente: Cliente, emoji: string)
	cliente.cara.Text = emoji
	local cabeza = cliente.modelo:FindFirstChild("Cabeza")
	if cabeza then
		for _, gui in cabeza:GetChildren() do
			if gui:IsA("BillboardGui") and gui.StudsOffsetWorldSpace.Y > 4 then
				gui:Destroy()
			end
		end
	end
end

return Clientes
