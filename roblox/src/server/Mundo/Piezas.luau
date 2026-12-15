-- Utilidades para construir el mundo con Parts de colores (sin modelos externos).
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local Tema = require(ReplicatedStorage:WaitForChild("Shared").Tema)

local Piezas = {}

function Piezas.parte(padre: Instance, props: { [string]: any }): Part
	local p = Instance.new("Part")
	p.Anchored = true
	p.TopSurface = Enum.SurfaceType.Smooth
	p.BottomSurface = Enum.SurfaceType.Smooth
	p.Material = Enum.Material.SmoothPlastic
	p.CastShadow = true
	if props.Shape then
		-- La forma va primero: al cambiarla Roblox reajusta el tamaño.
		p.Shape = props.Shape
	end
	for clave, valor in props do
		if clave ~= "Shape" then
			(p :: any)[clave] = valor
		end
	end
	p.Parent = padre
	return p
end

function Piezas.cuna(padre: Instance, props: { [string]: any }): WedgePart
	local p = Instance.new("WedgePart")
	p.Anchored = true
	p.Material = Enum.Material.SmoothPlastic
	for clave, valor in props do
		(p :: any)[clave] = valor
	end
	p.Parent = padre
	return p
end

-- Texto grande pintado en una cara de una parte.
function Piezas.rotulo(
	parte: BasePart,
	cara: Enum.NormalId,
	texto: string,
	colorTexto: Color3?,
	colorFondo: Color3?
): TextLabel
	local gui = Instance.new("SurfaceGui")
	gui.Face = cara
	gui.SizingMode = Enum.SurfaceGuiSizingMode.PixelsPerStud
	gui.PixelsPerStud = 40
	gui.LightInfluence = 0
	gui.Parent = parte
	local etiqueta = Instance.new("TextLabel")
	etiqueta.Size = UDim2.fromScale(1, 1)
	etiqueta.BackgroundTransparency = if colorFondo then 0 else 1
	etiqueta.BackgroundColor3 = colorFondo or Color3.new()
	etiqueta.Text = texto
	etiqueta.TextScaled = true
	etiqueta.Font = Tema.Fuente
	etiqueta.TextColor3 = colorTexto or Tema.Colores.Blanco
	etiqueta.Parent = gui
	local borde = Instance.new("UIStroke")
	borde.Thickness = 4
	borde.Color = Tema.Colores.Oscuro
	borde.Parent = etiqueta
	local margen = Instance.new("UIPadding")
	margen.PaddingLeft = UDim.new(0.04, 0)
	margen.PaddingRight = UDim.new(0.04, 0)
	margen.PaddingTop = UDim.new(0.08, 0)
	margen.PaddingBottom = UDim.new(0.08, 0)
	margen.Parent = etiqueta
	return etiqueta
end

-- Cartel que flota encima de una parte y siempre mira a la cámara.
function Piezas.flotante(parte: BasePart, texto: string, ancho: number, alto: number, altura: number): TextLabel
	local gui = Instance.new("BillboardGui")
	gui.Size = UDim2.fromScale(ancho, alto)
	gui.StudsOffsetWorldSpace = Vector3.new(0, altura, 0)
	gui.LightInfluence = 0
	gui.MaxDistance = 120
	gui.Parent = parte
	local etiqueta = Instance.new("TextLabel")
	etiqueta.Size = UDim2.fromScale(1, 1)
	etiqueta.BackgroundTransparency = 1
	etiqueta.Text = texto
	etiqueta.TextScaled = true
	etiqueta.Font = Tema.Fuente
	etiqueta.TextColor3 = Tema.Colores.Blanco
	etiqueta.Parent = gui
	local borde = Instance.new("UIStroke")
	borde.Thickness = 3
	borde.Color = Tema.Colores.Oscuro
	borde.Parent = etiqueta
	return etiqueta
end

function Piezas.aviso(parte: Instance, accion: string, objeto: string, duracion: number?): ProximityPrompt
	local p = Instance.new("ProximityPrompt")
	p.ActionText = accion
	p.ObjectText = objeto
	p.HoldDuration = duracion or 0
	p.MaxActivationDistance = 10
	p.RequiresLineOfSight = false
	p.Style = Enum.ProximityPromptStyle.Default
	p.Parent = parte
	return p
end

-- Árbol piruleta: palo blanco y bola de color.
function Piezas.piruleta(padre: Instance, posicion: Vector3, color: Color3, escala: number?)
	local e = escala or 1
	Piezas.parte(padre, {
		Shape = Enum.PartType.Cylinder,
		Size = Vector3.new(10 * e, 1.2 * e, 1.2 * e),
		CFrame = CFrame.new(posicion + Vector3.new(0, 5 * e, 0)) * CFrame.Angles(0, 0, math.pi / 2),
		Color = Tema.Colores.Blanco,
	})
	Piezas.parte(padre, {
		Shape = Enum.PartType.Ball,
		Size = Vector3.new(7, 7, 7) * e,
		Position = posicion + Vector3.new(0, 11 * e, 0),
		Color = color,
		Material = Enum.Material.Glass,
		Transparency = 0.05,
	})
end

return Piezas
